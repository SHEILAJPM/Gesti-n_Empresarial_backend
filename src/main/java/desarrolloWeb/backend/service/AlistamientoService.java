package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.ReporteVentasDtos.Despacho;
import desarrolloWeb.backend.dto.ReporteVentasDtos.Escaneo;
import desarrolloWeb.backend.dto.ReporteVentasDtos.LineaDespacho;
import desarrolloWeb.backend.entity.Alistamiento;
import desarrolloWeb.backend.entity.AlistamientoLinea;
import desarrolloWeb.backend.entity.EstadoVenta;
import desarrolloWeb.backend.entity.Producto;
import desarrolloWeb.backend.entity.Venta;
import desarrolloWeb.backend.entity.VentaItem;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.AlistamientoLineaRepository;
import desarrolloWeb.backend.repository.AlistamientoRepository;
import desarrolloWeb.backend.repository.GuiaRepository;
import desarrolloWeb.backend.repository.ProductoRepository;
import desarrolloWeb.backend.repository.VentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/* Alistamiento (picking) de pedidos con el escáner del celular.
   Almacén abre un pedido y escanea cada producto que saca del estante: el código de barras de fábrica o la etiqueta
   con el código interno. Cada escaneo suma 1 a su línea; si el producto no está en el pedido o ya se completó,
   avisa. Las cantidades fraccionadas (metros, kilos) se ajustan a mano. Completo → LISTO → se crea la guía. */
@Service
public class AlistamientoService {

    static final int DIAS_DESPACHO = 60;
    private static final Set<String> SIN_TRASLADO = Set.of("ZZ", "HUR");

    private final VentaRepository ventaRepository;
    private final GuiaRepository guiaRepository;
    private final ProductoRepository productoRepository;
    private final AlistamientoRepository alistamientoRepository;
    private final AlistamientoLineaRepository lineaRepository;

    public AlistamientoService(VentaRepository ventaRepository, GuiaRepository guiaRepository,
                               ProductoRepository productoRepository, AlistamientoRepository alistamientoRepository,
                               AlistamientoLineaRepository lineaRepository) {
        this.ventaRepository = ventaRepository;
        this.guiaRepository = guiaRepository;
        this.productoRepository = productoRepository;
        this.alistamientoRepository = alistamientoRepository;
        this.lineaRepository = lineaRepository;
    }

    /* Pedidos de los últimos 60 días con mercadería y sin guía: primero los listos, luego los en proceso */
    @Transactional(readOnly = true)
    public List<Despacho> pendientes() {
        LocalDate hoy = LocalDate.now(PortalService.ZONA);
        Set<Long> conGuia = new HashSet<>(guiaRepository.ventasConGuia());
        return ventaRepository.buscarPorEstadoYPeriodo(EstadoVenta.EMITIDA, hoy.minusDays(DIAS_DESPACHO), hoy).stream()
                .filter(v -> !conGuia.contains(v.getId()))
                .map(this::despacho)
                .filter(d -> !d.items().isEmpty())
                .sorted(Comparator.comparing((Despacho d) -> orden(d.estadoAlistamiento()))
                        .thenComparing(Despacho::fecha).thenComparing(Despacho::ventaId))
                .toList();
    }

    @Transactional(readOnly = true)
    public Despacho detalle(Long ventaId) {
        return despacho(venta(ventaId));
    }

    @Transactional
    public Escaneo escanear(Long ventaId, String codigo, String usuario) {
        Venta v = venta(ventaId);
        Alistamiento a = iniciar(v, usuario);
        if (Alistamiento.LISTO.equals(a.getEstado())) {
            throw new ReglaNegocioException("El pedido " + v.getNumeroComprobante() + " ya está listo para despachar");
        }
        String leido = codigo == null ? "" : codigo.trim();
        if (leido.isEmpty()) {
            throw new IllegalArgumentException("No se leyó ningún código");
        }
        Map<Long, Producto> productos = productosDe(v);
        List<VentaItem> coinciden = bienes(v).stream()
                .filter(i -> coincide(i, productos.get(i.getProductoId()), leido))
                .toList();
        if (coinciden.isEmpty()) {
            String nombre = productoRepository.findByCodigoBarras(leido)
                    .or(() -> productoRepository.findFirstByCodigoIgnoreCase(leido))
                    .map(p -> p.getDescripcion() + " (" + p.getCodigo() + ")").orElse(null);
            throw new ReglaNegocioException(nombre == null
                    ? "Código " + leido + " no reconocido: no corresponde a ningún producto"
                    : nombre + " no está en este pedido. Devuélvelo al estante.");
        }
        Map<Integer, AlistamientoLinea> lineas = lineas(v);
        VentaItem destino = coinciden.stream()
                .filter(i -> lineas.get(i.getOrden()).getAlistado().compareTo(i.getCantidad()) < 0)
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException("Ya alistaste todo lo pedido de " + coinciden.getFirst().getDescripcion()
                        + " (" + texto(coinciden.getFirst().getCantidad()) + "). No saques más."));
        AlistamientoLinea l = lineas.get(destino.getOrden());
        BigDecimal falta = destino.getCantidad().subtract(l.getAlistado());
        l.setAlistado(l.getAlistado().add(BigDecimal.ONE.min(falta)).setScale(3, RoundingMode.HALF_UP));
        return new Escaneo(despacho(v), destino.getDescripcion(), l.getAlistado(), destino.getCantidad(),
                l.getAlistado().compareTo(destino.getCantidad()) >= 0);
    }

    /* Ajuste manual (productos sin etiqueta o cantidades fraccionadas) */
    @Transactional
    public Despacho fijar(Long ventaId, int orden, BigDecimal cantidad, String usuario) {
        Venta v = venta(ventaId);
        Alistamiento a = iniciar(v, usuario);
        if (Alistamiento.LISTO.equals(a.getEstado())) {
            throw new ReglaNegocioException("El pedido ya está listo; reábrelo para cambiarlo");
        }
        VentaItem item = bienes(v).stream().filter(i -> i.getOrden() == orden).findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("El pedido no tiene la línea " + orden));
        if (cantidad == null || cantidad.signum() < 0 || cantidad.compareTo(item.getCantidad()) > 0) {
            throw new IllegalArgumentException("La cantidad alistada debe estar entre 0 y " + texto(item.getCantidad()));
        }
        lineas(v).get(orden).setAlistado(cantidad.setScale(3, RoundingMode.HALF_UP));
        return despacho(v);
    }

    /* Todo completo → LISTO */
    @Transactional
    public Despacho terminar(Long ventaId, String usuario, String observacion) {
        Venta v = venta(ventaId);
        Alistamiento a = iniciar(v, usuario);
        Map<Integer, AlistamientoLinea> lineas = lineas(v);
        List<String> faltan = new ArrayList<>();
        for (VentaItem i : bienes(v)) {
            BigDecimal falta = i.getCantidad().subtract(lineas.get(i.getOrden()).getAlistado());
            if (falta.signum() > 0) faltan.add(texto(falta) + " " + i.getUnidad() + " de " + i.getDescripcion());
        }
        if (!faltan.isEmpty()) {
            throw new ReglaNegocioException("Todavía faltan: " + String.join("; ", faltan));
        }
        a.setEstado(Alistamiento.LISTO);
        a.setTerminadoPor(usuario);
        a.setTerminadoEn(LocalDateTime.now(PortalService.ZONA));
        a.setObservacion(observacion == null || observacion.isBlank() ? null : observacion.trim());
        return despacho(v);
    }

    /* Vuelve a EN_PROCESO (se encontró un error) conservando lo alistado */
    @Transactional
    public Despacho reabrir(Long ventaId) {
        Venta v = venta(ventaId);
        alistamientoRepository.findById(ventaId).ifPresent(a -> {
            a.setEstado(Alistamiento.EN_PROCESO);
            a.setTerminadoPor(null);
            a.setTerminadoEn(null);
        });
        return despacho(v);
    }

    // ---------- Internos ----------

    private Alistamiento iniciar(Venta v, String usuario) {
        return alistamientoRepository.findById(v.getId()).orElseGet(() -> {
            Alistamiento a = new Alistamiento();
            a.setVentaId(v.getId());
            a.setIniciadoPor(usuario);
            a.setIniciadoEn(LocalDateTime.now(PortalService.ZONA));
            return alistamientoRepository.save(a);
        });
    }

    /* Una fila por línea de la venta (se crean al primer uso) */
    private Map<Integer, AlistamientoLinea> lineas(Venta v) {
        Map<Integer, AlistamientoLinea> mapa = new HashMap<>();
        lineaRepository.findByVentaId(v.getId()).forEach(l -> mapa.put(l.getOrden(), l));
        for (VentaItem i : bienes(v)) {
            mapa.computeIfAbsent(i.getOrden(), o -> lineaRepository.save(new AlistamientoLinea(v.getId(), o)));
        }
        return mapa;
    }

    private Despacho despacho(Venta v) {
        Optional<Alistamiento> a = alistamientoRepository.findById(v.getId());
        Map<Integer, BigDecimal> alistado = new HashMap<>();
        lineaRepository.findByVentaId(v.getId()).forEach(l -> alistado.put(l.getOrden(), l.getAlistado()));
        Map<Long, Producto> productos = productosDe(v);
        List<LineaDespacho> items = bienes(v).stream()
                .map(i -> {
                    Producto p = productos.get(i.getProductoId());
                    return new LineaDespacho(i.getOrden(), i.getProductoId(), i.getCodigo(), p == null ? null : p.getCodigoBarras(),
                            i.getDescripcion(), i.getUnidad(), i.getCantidad(), alistado.getOrDefault(i.getOrden(), BigDecimal.ZERO));
                })
                .toList();
        int pedidas = items.stream().mapToInt(i -> i.cantidad().setScale(0, RoundingMode.CEILING).intValue()).sum();
        int alistadas = items.stream().mapToInt(i -> i.alistado().setScale(0, RoundingMode.FLOOR).intValue()).sum();
        String estado = a.map(Alistamiento::getEstado).orElse("PENDIENTE");
        return new desarrolloWeb.backend.dto.ReporteVentasDtos.Despacho(v.getId(), v.getNumeroComprobante(), v.getFecha(),
                v.getCliente().getDocumento(), v.getCliente().getNombre(), v.getEmitidaPor(), items, estado,
                a.map(x -> x.getTerminadoPor() != null ? x.getTerminadoPor() : x.getIniciadoPor()).orElse(null),
                a.map(Alistamiento::getTerminadoEn).orElse(null), pedidas, alistadas);
    }

    private static List<VentaItem> bienes(Venta v) {
        return v.getItems().stream().filter(i -> !SIN_TRASLADO.contains(i.getUnidad())).toList();
    }

    private Map<Long, Producto> productosDe(Venta v) {
        Map<Long, Producto> mapa = new HashMap<>();
        List<Long> ids = v.getItems().stream().map(VentaItem::getProductoId).filter(java.util.Objects::nonNull).toList();
        productoRepository.findAllById(ids).forEach(p -> mapa.put(p.getId(), p));
        return mapa;
    }

    /* El código leído es el de barras del producto, su código interno o el código copiado en la línea */
    private static boolean coincide(VentaItem i, Producto p, String leido) {
        return (p != null && p.getCodigoBarras() != null && p.getCodigoBarras().equalsIgnoreCase(leido))
                || (p != null && p.getCodigo().equalsIgnoreCase(leido))
                || (i.getCodigo() != null && i.getCodigo().equalsIgnoreCase(leido));
    }

    private Venta venta(Long ventaId) {
        Venta v = ventaRepository.findById(ventaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el pedido " + ventaId));
        if (v.getEstado() != EstadoVenta.EMITIDA) {
            throw new ReglaNegocioException("La venta " + v.getNumeroComprobante() + " está anulada");
        }
        return v;
    }

    private static int orden(String estado) {
        return switch (estado) {
            case "LISTO" -> 0;
            case "EN_PROCESO" -> 1;
            default -> 2;
        };
    }

    private static String texto(BigDecimal n) {
        return n.stripTrailingZeros().toPlainString();
    }
}
