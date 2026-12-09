package desarrolloWeb.backend.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import desarrolloWeb.backend.dto.AsientoDtos.CrearRequest;
import desarrolloWeb.backend.dto.AsientoDtos.LineaRequest;
import desarrolloWeb.backend.dto.AsientoDtos.Response;
import desarrolloWeb.backend.entity.MovimientoBancario;
import desarrolloWeb.backend.entity.EventoContablePendiente;
import desarrolloWeb.backend.entity.ReglaContable;
import desarrolloWeb.backend.entity.ReglaContableLinea;
import desarrolloWeb.backend.evento.EventosContables;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.EventoContablePendienteRepository;
import desarrolloWeb.backend.repository.AsientoRepository;
import desarrolloWeb.backend.repository.MovimientoBancarioRepository;
import desarrolloWeb.backend.repository.ReglaContableRepository;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class MotorContableEventService {
    private final EventoContablePendienteRepository eventoRepository;
    private final ReglaContableRepository reglaRepository;
    private final AsientoService asientoService;
    private final AsientoRepository asientoRepository;
    private final MovimientoBancarioRepository movimientoRepository;
    private final ObjectMapper objectMapper;

    public MotorContableEventService(EventoContablePendienteRepository eventoRepository,
                                     ReglaContableRepository reglaRepository,
                                     AsientoService asientoService, AsientoRepository asientoRepository,
                                     MovimientoBancarioRepository movimientoRepository) {
        this.eventoRepository = eventoRepository;
        this.reglaRepository = reglaRepository;
        this.asientoService = asientoService;
        this.asientoRepository = asientoRepository;
        this.movimientoRepository = movimientoRepository;
        this.objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    }

    /** Persiste el evento en la misma transacción que el módulo operativo. */
    @EventListener
    @Transactional
    public void recibir(Object evento) {
        Contexto contexto = contexto(evento);
        if (contexto == null || contexto.origenId() == null) return;
        EventoContablePendiente pendiente = new EventoContablePendiente();
        pendiente.setEventoTipo(contexto.tipo());
        pendiente.setOrigenTipo(contexto.origenTipo());
        pendiente.setOrigenId(contexto.origenId());
        try {
            pendiente.setPayloadJson(objectMapper.writeValueAsString(evento));
        } catch (JsonProcessingException e) {
            throw new ReglaNegocioException("No se pudo registrar el evento contable");
        }
        pendiente.setEstado(EventoContablePendiente.Estado.PENDIENTE);
        pendiente.setCreadoEn(LocalDateTime.now(PortalService.ZONA));
        eventoRepository.save(pendiente);
    }

    @Scheduled(fixedDelayString = "${contabilidad.eventos.reintento-ms:30000}")
    @Transactional
    public void procesarPendientes() {
        List<EventoContablePendiente> pendientes = eventoRepository.findTop50ByEstadoInOrderByCreadoEnAsc(
                List.of(EventoContablePendiente.Estado.PENDIENTE, EventoContablePendiente.Estado.ERROR));
        for (EventoContablePendiente pendiente : pendientes) procesar(pendiente);
    }

    private void procesar(EventoContablePendiente pendiente) {
        pendiente.setIntentos(pendiente.getIntentos() + 1);
        try {
            Object evento = deserializar(pendiente);
            Contexto contexto = contexto(evento);
            List<ReglaContable> reglas = reglaRepository.buscarActivasPorEvento(contexto.tipo()).stream()
                    .filter(r -> r.getSubtipo() == null || r.getSubtipo().equals(contexto.subtipo()))
                    .toList();
            ReglaContable regla = reglas.stream().filter(r -> r.getSubtipo() != null).findFirst()
                    .orElseGet(() -> reglas.stream().findFirst()
                            .orElseThrow(() -> new ReglaNegocioException("No hay regla contable activa para "
                                    + contexto.tipo() + (contexto.subtipo() == null ? "" : "/" + contexto.subtipo()))));
            List<LineaRequest> lineas = new ArrayList<>();
            for (ReglaContableLinea linea : regla.getLineas()) {
                BigDecimal monto = contexto.montos().getOrDefault(linea.getFormulaMonto(), BigDecimal.ZERO)
                        .setScale(2, java.math.RoundingMode.HALF_UP);
                if (monto.signum() == 0) continue;
                boolean reversoCompra = evento instanceof EventosContables.CompraContabilizableEvent compra
                        && compra.esAnulacion();
                ReglaContableLinea.Lado lado = reversoCompra
                        ? (linea.getLado() == ReglaContableLinea.Lado.DEBE
                            ? ReglaContableLinea.Lado.HABER : ReglaContableLinea.Lado.DEBE)
                        : linea.getLado();
                lineas.add(new LineaRequest(linea.getCuenta().getId(),
                        linea.getCentroCosto() == null ? null : linea.getCentroCosto().getId(),
                        linea.getGlosaPlantilla().replace("{referencia}", contexto.referencia()),
                        lado == ReglaContableLinea.Lado.DEBE ? monto : BigDecimal.ZERO.setScale(2),
                        lado == ReglaContableLinea.Lado.HABER ? monto : BigDecimal.ZERO.setScale(2),
                        contexto.documento(), contexto.referencia()));
            }
            if (lineas.isEmpty()) throw new ReglaNegocioException("La regla no produjo líneas con importe mayor a cero");
            Response contabilizado = asientoService.contabilizar(new CrearRequest(contexto.fecha(), regla.getDiario().getId(),
                    contexto.glosa(), contexto.origenTipo(), contexto.origenId(), "PEN", new BigDecimal("1.0000"), lineas),
                    contexto.usuario());
            if (evento instanceof EventosContables.ConciliacionContabilizableEvent conciliacion) {
                MovimientoBancario movimiento = movimientoRepository.findById(conciliacion.movimientoBancarioId())
                        .orElseThrow(() -> new ReglaNegocioException("No existe el movimiento bancario conciliado"));
                movimiento.setAsiento(asientoRepository.getReferenceById(contabilizado.id()));
                movimientoRepository.save(movimiento);
            }
            pendiente.setEstado(EventoContablePendiente.Estado.PROCESADO);
            pendiente.setProcesadoEn(LocalDateTime.now(PortalService.ZONA));
            pendiente.setUltimoError(null);
        } catch (Exception e) {
            pendiente.setEstado(EventoContablePendiente.Estado.ERROR);
            String error = e.getMessage() == null ? "Error al contabilizar el evento" : e.getMessage();
            pendiente.setUltimoError(error.substring(0, Math.min(500, error.length())));
        }
    }

    private Object deserializar(EventoContablePendiente p) throws JsonProcessingException {
        return switch (p.getEventoTipo()) {
            case "VENTA" -> objectMapper.readValue(p.getPayloadJson(), EventosContables.VentaContabilizableEvent.class);
            case "COMPRA" -> objectMapper.readValue(p.getPayloadJson(), EventosContables.CompraContabilizableEvent.class);
            case "COBRO" -> objectMapper.readValue(p.getPayloadJson(), EventosContables.CobroContabilizableEvent.class);
            case "PAGO" -> objectMapper.readValue(p.getPayloadJson(), EventosContables.PagoContabilizableEvent.class);
            case "NOTA" -> objectMapper.readValue(p.getPayloadJson(), EventosContables.NotaContabilizableEvent.class);
            case "MOVIMIENTO_INVENTARIO" -> objectMapper.readValue(p.getPayloadJson(), EventosContables.MovimientoInventarioContabilizableEvent.class);
            case "DEPRECIACION" -> objectMapper.readValue(p.getPayloadJson(), EventosContables.DepreciacionContabilizableEvent.class);
            case "CONCILIACION_BANCARIA" -> objectMapper.readValue(p.getPayloadJson(), EventosContables.ConciliacionContabilizableEvent.class);
            default -> throw new ReglaNegocioException("Tipo de evento contable no reconocido");
        };
    }

    private record Contexto(String tipo, String subtipo, String origenTipo, Long origenId, java.time.LocalDate fecha,
                            String glosa, String referencia, String documento, String usuario,
                            Map<ReglaContableLinea.FormulaMonto, BigDecimal> montos) {}

    private static Contexto contexto(Object e) {
        if (e instanceof EventosContables.VentaContabilizableEvent x) {
            return contexto("VENTA", x.esAnulacion() ? "ANULACION" : x.tipoComprobante().name(),
                    x.esAnulacion() ? "VENTA_ANULACION" : "VENTA", x.ventaId(), x.fecha(), "Venta " + x.numeroComprobante(),
                    x.numeroComprobante(), x.documentoCliente(), x.usuario(), montos(x.base(), x.igv(), x.total(), null));
        }
        if (e instanceof EventosContables.CompraContabilizableEvent x)
            return contexto("COMPRA", x.esAnulacion() ? "ANULACION" : null,
                    x.esAnulacion() ? "COMPRA_ANULACION" : "COMPRA", x.compraId(), x.fecha(),
                    (x.esAnulacion() ? "Reverso de compra " : "Compra ") + x.numeroComprobante(),
                    x.numeroComprobante(), x.rucProveedor(), x.usuario(), montos(x.base(), x.igv(), x.total(), null));
        if (e instanceof EventosContables.CobroContabilizableEvent x)
            return contexto("COBRO", x.medio(), "COBRO", x.cobroId(), x.fecha(), "Cobro " + x.numeroComprobante(),
                    x.referencia(), x.documentoCliente(), x.usuario(), montos(null, null, null, x.monto()));
        if (e instanceof EventosContables.PagoContabilizableEvent x)
            return contexto("PAGO", x.tipoBeneficiario(), "PAGO", x.pagoId(), x.fecha(), x.concepto(),
                    x.concepto(), x.documentoBeneficiario(), x.usuario(), montos(null, null, null, x.monto()));
        if (e instanceof EventosContables.NotaContabilizableEvent x)
            return contexto("NOTA", x.tipo().name(), "NOTA", x.notaId(), x.fecha(), "Nota " + x.numeroNota(),
                    x.numeroNota() + " / " + x.numeroVentaRef(), x.documentoCliente(), x.usuario(), montos(x.base(), x.igv(), x.total(), null));
        if (e instanceof EventosContables.MovimientoInventarioContabilizableEvent x)
            return contexto("MOVIMIENTO_INVENTARIO", x.motivo().name(), "MOVIMIENTO_INVENTARIO", x.movimientoId(), x.fecha(),
                    x.descripcionProducto(), x.referencia(), null, x.usuario(), montos(null, null, null, x.costoTotal()));
        if (e instanceof EventosContables.DepreciacionContabilizableEvent x)
            return contexto("DEPRECIACION", null, "DEPRECIACION", x.depreciacionId(), x.fecha(), "Depreciación " + x.codigoActivo(),
                    x.codigoActivo(), null, x.usuario(), montos(null, null, null, x.monto()));
        if (e instanceof EventosContables.ConciliacionContabilizableEvent x)
            return contexto("CONCILIACION_BANCARIA", x.subtipo(), "CONCILIACION_BANCARIA", x.movimientoBancarioId(), x.fecha(),
                    x.descripcion(), x.referencia(), null, x.usuario(), montos(null, null, null, x.monto().abs()));
        return null;
    }

    private static Contexto contexto(String tipo, String subtipo, String origenTipo, Long origenId,
                                     java.time.LocalDate fecha, String glosa, String referencia, String documento,
                                     String usuario, Map<ReglaContableLinea.FormulaMonto, BigDecimal> montos) {
        return new Contexto(tipo, subtipo, origenTipo, origenId, fecha, glosa,
                referencia == null ? "" : referencia, documento, usuario, montos);
    }

    private static Map<ReglaContableLinea.FormulaMonto, BigDecimal> montos(BigDecimal base, BigDecimal igv,
                                                                            BigDecimal total, BigDecimal monto) {
        Map<ReglaContableLinea.FormulaMonto, BigDecimal> map = new EnumMap<>(ReglaContableLinea.FormulaMonto.class);
        map.put(ReglaContableLinea.FormulaMonto.BASE, cero(base));
        map.put(ReglaContableLinea.FormulaMonto.IGV, cero(igv));
        map.put(ReglaContableLinea.FormulaMonto.TOTAL, cero(total));
        map.put(ReglaContableLinea.FormulaMonto.MONTO, cero(monto));
        map.put(ReglaContableLinea.FormulaMonto.COSTO, cero(monto));
        return map;
    }

    private static BigDecimal cero(BigDecimal monto) { return monto == null ? BigDecimal.ZERO : monto; }
}
