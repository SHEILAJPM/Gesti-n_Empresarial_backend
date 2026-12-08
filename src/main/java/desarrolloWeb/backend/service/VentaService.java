package desarrolloWeb.backend.service;

import desarrolloWeb.backend.util.UsuarioActual;
import desarrolloWeb.backend.dto.TicketPromedioResponse;
import desarrolloWeb.backend.dto.ComunicacionBajaResponse;
import desarrolloWeb.backend.dto.VentaRequest;
import desarrolloWeb.backend.dto.VentaResponse;
import desarrolloWeb.backend.dto.VentasPorComprobante;
import desarrolloWeb.backend.entity.Cliente;
import desarrolloWeb.backend.entity.EstadoVenta;
import desarrolloWeb.backend.entity.EstadoBaja;
import desarrolloWeb.backend.entity.EstadoSunat;
import desarrolloWeb.backend.entity.FormaPago;
import desarrolloWeb.backend.entity.MovimientoStock;
import desarrolloWeb.backend.entity.Producto;
import desarrolloWeb.backend.entity.TipoComprobante;
import desarrolloWeb.backend.entity.TipoSerie;
import desarrolloWeb.backend.entity.Venta;
import desarrolloWeb.backend.entity.VentaCuota;
import desarrolloWeb.backend.entity.VentaItem;
import desarrolloWeb.backend.evento.EventosContables.VentaContabilizableEvent;
import desarrolloWeb.backend.repository.ProductoRepository;
import desarrolloWeb.backend.util.UnidadMedida;
import desarrolloWeb.backend.util.MontoEnLetras;
import desarrolloWeb.backend.util.PromedioMonetario;
import desarrolloWeb.backend.util.HuellaSolicitud;
import desarrolloWeb.backend.util.PlazoBaja;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.ClienteRepository;
import desarrolloWeb.backend.repository.VentaRepository;
import desarrolloWeb.backend.util.CalculadoraTributaria;
import desarrolloWeb.backend.util.ValidadorDocumento;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class VentaService {

    private final VentaRepository ventaRepository;
    private final ClienteRepository clienteRepository;
    private final ConfiguracionTributariaService configuracionService;
    private final FacturacionService facturacionService;
    private final ProductoRepository productoRepository;
    private final InventarioService inventarioService;
    private final CorrelativoService correlativoService;
    private final IdempotenciaService idempotenciaService;
    @Autowired(required = false)
    private ParametroNormativoService parametros;
    private final CalculadoraTributaria calculadora = new CalculadoraTributaria();
    private final ValidadorDocumento validador = new ValidadorDocumento();
    @Autowired(required = false)
    private ApplicationEventPublisher eventPublisher;

    public VentaService(VentaRepository ventaRepository,
                        ClienteRepository clienteRepository,
                        ConfiguracionTributariaService configuracionService,
                        FacturacionService facturacionService,
                        ProductoRepository productoRepository,
                        InventarioService inventarioService,
                        CorrelativoService correlativoService,
                        IdempotenciaService idempotenciaService) {
        this.productoRepository = productoRepository;
        this.inventarioService = inventarioService;
        this.ventaRepository = ventaRepository;
        this.clienteRepository = clienteRepository;
        this.configuracionService = configuracionService;
        this.facturacionService = facturacionService;
        this.correlativoService = correlativoService;
        this.idempotenciaService = idempotenciaService;
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'VENDEDOR')")
    @Transactional
    public VentaResponse registrar(VentaRequest request) {
        return registrarInterno(request);
    }

    /* Emisión con Idempotency-Key: misma clave + mismo cuerpo devuelve la venta ya creada (reintento seguro
       tras un timeout de red). Una clave distinta o un cuerpo distinto se tratan como operaciones nuevas. */
    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'VENDEDOR')")
    @Transactional
    public VentaResponse registrar(VentaRequest request, String clave) {
        if (clave == null || clave.isBlank()) {
            return registrarInterno(request);
        }
        String limpia = clave.trim();
        String huella = HuellaSolicitud.calcular(request);
        String usuario = UsuarioActual.nombre();
        Optional<Long> previa = idempotenciaService.buscarVenta(limpia, usuario, huella);
        if (previa.isPresent()) {
            return toResponse(obtenerEntidad(previa.get()), true);
        }
        idempotenciaService.reclamar(limpia, usuario, huella);
        VentaResponse creada = registrarInterno(request);
        idempotenciaService.completar(limpia, usuario, creada.id());
        return creada;
    }

    private VentaResponse registrarInterno(VentaRequest request) {
        Cliente cliente = clienteRepository.findByDocumento(request.documentoCliente())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe un cliente con documento " + request.documentoCliente()));

        TipoComprobante tipo = validador.tipoComprobantePara(cliente.getDocumento());
        // El número lo asigna el servidor desde series_comprobante: lo que envíe el cliente se ignora

        BigDecimal tasa = configuracionService.obtenerTasaVigente(ConfiguracionTributariaService.CODIGO_IGV);
        List<VentaItem> lineas = construirLineas(request.items(), tasa);
        BigDecimal base;
        if (!lineas.isEmpty()) {
            base = lineas.stream().map(VentaItem::getValorVenta).reduce(BigDecimal.ZERO, BigDecimal::add);
        } else if (request.montoSinIgv() != null) {
            base = request.montoSinIgv().setScale(2, RoundingMode.HALF_UP);
        } else {
            throw new IllegalArgumentException("Agrega al menos un producto o servicio al comprobante");
        }
        if (base.signum() <= 0) {
            throw new IllegalArgumentException("El total del comprobante debe ser mayor a cero");
        }
        BigDecimal total = calculadora.calcularTotal(base, tasa);

        // Se reserva el correlativo recién cuando la venta es válida; si algo falla, la transacción lo devuelve
        String numero = correlativoService.siguiente(TipoSerie.paraVenta(tipo));

        Venta venta = new Venta();
        venta.setCliente(cliente);
        venta.setTipoComprobante(tipo);
        venta.setNumeroComprobante(numero);
        venta.setFecha(request.fecha());
        venta.setMontoSinIgv(base);
        venta.setIgv(calculadora.calcularIgv(base, tasa));
        venta.setMontoTotal(total);
        venta.setTasaAplicada(tasa);
        venta.setEstado(EstadoVenta.EMITIDA);
        venta.setObservaciones(request.observaciones() == null || request.observaciones().isBlank()
                ? null : request.observaciones().trim());
        venta.setEmitidaPor(UsuarioActual.nombre());
        venta.setAlmacenId(request.almacenId());
        lineas.forEach(venta::agregarItem);
        aplicarFormaPago(venta, tipo, request, total);

        Venta guardada = ventaRepository.save(venta);
        // Descuenta el stock antes de enviar: si falta mercadería se revierte todo y SUNAT no recibe nada
        inventarioService.registrarVenta(guardada);
        // Se envía como comprobante electrónico; si el proveedor falla, la venta queda registrada con estado ERROR
        facturacionService.emitir(guardada);
        publicarEvento(guardada, false);
        return toResponse(guardada, true);
    }

    /* Líneas del comprobante: valor de venta = cantidad × precio sin IGV; el IGV de cada línea se redondea aparte */
    private List<VentaItem> construirLineas(List<VentaRequest.Item> items, BigDecimal tasa) {
        if (items == null) {
            return List.of();
        }
        List<VentaItem> lineas = new ArrayList<>();
        for (VentaRequest.Item i : items) {
            VentaItem linea = new VentaItem();
            String codigo = i.codigo() == null || i.codigo().isBlank() ? null : i.codigo().trim().toUpperCase();
            if (i.productoId() != null) {
                Producto producto = productoRepository.findById(i.productoId())
                        .orElseThrow(() -> new IllegalArgumentException("No existe el producto " + i.productoId()));
                if (!producto.isActivo()) {
                    throw new IllegalArgumentException("El producto " + producto.getCodigo() + " está desactivado");
                }
                linea.setProductoId(producto.getId());
                if (codigo == null) {
                    codigo = producto.getCodigo();
                }
            }
            BigDecimal cantidad = i.cantidad().setScale(3, RoundingMode.HALF_UP);
            BigDecimal valorUnitario = i.valorUnitario().setScale(2, RoundingMode.HALF_UP);
            BigDecimal valorVenta = cantidad.multiply(valorUnitario).setScale(2, RoundingMode.HALF_UP);
            linea.setCodigo(codigo);
            linea.setDescripcion(i.descripcion().trim());
            linea.setUnidad(UnidadMedida.validar(i.unidad()));
            linea.setCantidad(cantidad);
            linea.setValorUnitario(valorUnitario);
            linea.setValorVenta(valorVenta);
            linea.setIgv(calculadora.calcularIgv(valorVenta, tasa));
            lineas.add(linea);
        }
        return lineas;
    }

    /* Al crédito: solo con factura, con cuotas posteriores a la emisión que sumen el total (exigencia de SUNAT) */
    private static void aplicarFormaPago(Venta venta, TipoComprobante tipo, VentaRequest request, BigDecimal total) {
        FormaPago forma = request.formaPago() == null ? FormaPago.CONTADO : request.formaPago();
        venta.setFormaPago(forma);
        if (forma == FormaPago.CONTADO) {
            return;
        }
        if (tipo != TipoComprobante.FACTURA) {
            throw new IllegalArgumentException("Las ventas al crédito se emiten con factura (cliente con RUC)");
        }
        List<VentaRequest.Cuota> cuotas = request.cuotas() == null ? List.of() : request.cuotas();
        if (cuotas.isEmpty()) {
            throw new IllegalArgumentException("Una venta al crédito necesita al menos una cuota");
        }
        BigDecimal suma = BigDecimal.ZERO;
        LocalDate anterior = request.fecha();
        for (VentaRequest.Cuota c : cuotas) {
            if (!c.fechaVencimiento().isAfter(anterior)) {
                throw new IllegalArgumentException("Cada cuota debe vencer después de la fecha de emisión y de la cuota anterior");
            }
            anterior = c.fechaVencimiento();
            VentaCuota cuota = new VentaCuota();
            cuota.setFechaVencimiento(c.fechaVencimiento());
            cuota.setMonto(c.monto().setScale(2, RoundingMode.HALF_UP));
            venta.agregarCuota(cuota);
            suma = suma.add(cuota.getMonto());
        }
        if (suma.compareTo(total) != 0) {
            throw new IllegalArgumentException("Las cuotas suman S/ " + suma + " y deben sumar el total de S/ " + total);
        }
    }

    /* Consulta a SUNAT/APISUNAT el estado actual del comprobante */
    @Transactional
    public VentaResponse consultarSunat(Long id) {
        Venta venta = obtenerEntidad(id);
        facturacionService.consultar(venta);
        return toResponse(venta);
    }

    /* Reintenta el envío de un comprobante que falló o fue rechazado */
    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'VENDEDOR')")
    @Transactional
    public VentaResponse reenviarSunat(Long id) {
        Venta venta = obtenerEntidad(id);
        if (venta.getEstado() == EstadoVenta.ANULADA) {
            throw new ReglaNegocioException("No se envía a SUNAT una venta anulada");
        }
        facturacionService.emitir(venta);
        return toResponse(venta);
    }

    /* Siguiente número que se asignaría (solo vista previa; la emisión reserva el correlativo de verdad) */
    @Transactional(readOnly = true)
    public String siguienteNumero(TipoComprobante tipo) {
        return correlativoService.previsualizar(TipoSerie.paraVenta(tipo));
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listarTodas() {
        return mapear(ventaRepository.listarConCliente());
    }

    /* Con el detalle completo: líneas y cuotas */
    @Transactional(readOnly = true)
    public VentaResponse buscarPorId(Long id) {
        return toResponse(obtenerEntidad(id), true);
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listarPorCliente(Long clienteId) {
        return mapear(ventaRepository.buscarPorCliente(clienteId));
    }

    @Transactional(readOnly = true)
    public List<VentaResponse> listarPorPeriodo(LocalDate desde, LocalDate hasta) {
        validarPeriodo(desde, hasta);
        return mapear(ventaRepository.buscarPorPeriodo(desde, hasta));
    }

    @Transactional(readOnly = true)
    public BigDecimal calcularTotalIgvPeriodo(LocalDate desde, LocalDate hasta) {
        validarPeriodo(desde, hasta);
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (Venta venta : ventaRepository.buscarPorEstadoYPeriodo(EstadoVenta.EMITIDA, desde, hasta)) {
            total = total.add(venta.getIgv());
        }
        return total;
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'CONTABILIDAD')")
    @Transactional
    public VentaResponse anular(Long id) {
        Venta venta = obtenerEntidad(id);
        if (venta.getEstado() == EstadoVenta.ANULADA) {
            throw new ReglaNegocioException("La venta " + venta.getNumeroComprobante() + " ya está anulada");
        }

        if (venta.getSunat().getEstado() == EstadoSunat.ACEPTADO) {
            String codigo = venta.getTipoComprobante() == TipoComprobante.FACTURA
                    ? ParametroNormativoService.PLAZO_BAJA_FACTURA_DIAS
                    : ParametroNormativoService.PLAZO_BAJA_BOLETA_DIAS;
            int defecto = venta.getTipoComprobante() == TipoComprobante.FACTURA ? 7 : 0;
            int dias = parametros == null ? defecto : parametros.obtenerEntero(codigo, venta.getFecha(), defecto);
            if (!PlazoBaja.permite(venta.getFecha(), LocalDate.now(PortalService.ZONA), dias)) {
                throw new ReglaNegocioException("Venció el plazo para comunicar la baja de " + venta.getNumeroComprobante()
                        + ". Registra una nota de crédito con el motivo de anulación.");
            }
        }

        venta.setEstado(EstadoVenta.ANULADA);
        // La mercadería vuelve al almacén (solo lo que no regresó antes con notas de crédito)
        inventarioService.devolverVenta(venta, MovimientoStock.Motivo.ANULACION_VENTA, venta.getNumeroComprobante() + " anulada");
        // Si SUNAT ya aceptó el comprobante, se envía la baja; si falla queda en ERROR y se reintenta
        facturacionService.anular(venta, "Anulación de la operación");
        publicarEvento(venta, true);
        return toResponse(venta);
    }

    private void publicarEvento(Venta venta, boolean esAnulacion) {
        if (eventPublisher == null) return;
        eventPublisher.publishEvent(new VentaContabilizableEvent(venta.getId(), venta.getNumeroComprobante(),
                venta.getFecha(), venta.getTipoComprobante(), venta.getMontoSinIgv(), venta.getIgv(),
                venta.getMontoTotal(), venta.getCliente().getDocumento(), UsuarioActual.nombre(), esAnulacion));
    }

    /* Reintenta la comunicación de baja de una venta anulada cuyo comprobante sí fue aceptado */
    @PreAuthorize("hasAnyRole('ADMIN', 'CONTABILIDAD')")
    @Transactional
    public VentaResponse reintentarBaja(Long id) {
        Venta venta = obtenerEntidad(id);
        validarBajaDeVentaAnulada(venta);
        facturacionService.reintentarBaja(venta);
        return toResponse(venta);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'CONTABILIDAD')")
    @Transactional(readOnly = true)
    public List<VentaResponse> listarBajasPendientes() {
        return ventaRepository.listarBajasPendientes(List.of(EstadoBaja.PENDIENTE, EstadoBaja.ERROR),
                        desarrolloWeb.backend.entity.EstadoSunat.ACEPTADO)
                .stream().map(this::toResponse).toList();
    }

    /* Igual que reintentarBaja, pero lo llama el planificador: no hay usuario autenticado que autorizar */
    @Transactional
    public void reintentarBajaProgramada(Long id) {
        Venta venta = obtenerEntidad(id);
        if (venta.getEstado() != EstadoVenta.ANULADA) {
            return;
        }
        facturacionService.reintentarBaja(venta);
    }

    private static void validarBajaDeVentaAnulada(Venta venta) {
        if (venta.getEstado() != EstadoVenta.ANULADA) {
            throw new ReglaNegocioException("Solo se reintenta la baja de una venta anulada");
        }
    }

    @Transactional(readOnly = true)
    public List<VentasPorComprobante> contarPorComprobante() {
        List<VentasPorComprobante> reporte = new ArrayList<>();
        for (TipoComprobante tipo : TipoComprobante.values()) {
            reporte.add(new VentasPorComprobante(tipo,
                    ventaRepository.contarPorTipoComprobante(tipo, EstadoVenta.EMITIDA)));
        }
        return reporte;
    }

    @Transactional(readOnly = true)
    public TicketPromedioResponse calcularTicketPromedio(LocalDate desde, LocalDate hasta) {
        validarPeriodo(desde, hasta);
        VentaRepository.ResumenMonto resumen = ventaRepository.resumirMontoSinIgv(EstadoVenta.EMITIDA, desde, hasta);
        long cantidad = resumen == null || resumen.getCantidad() == null ? 0 : resumen.getCantidad();
        BigDecimal ticket = PromedioMonetario.promedio(resumen == null ? null : resumen.getTotal(), cantidad);
        return new TicketPromedioResponse(desde, hasta, ticket);
    }

    private Venta obtenerEntidad(Long id) {
        return ventaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe una venta con id " + id));
    }

    private void validarPeriodo(LocalDate desde, LocalDate hasta) {
        if (desde.isAfter(hasta)) {
            throw new IllegalArgumentException("La fecha 'desde' no puede ser posterior a 'hasta'");
        }
    }

    private List<VentaResponse> mapear(List<Venta> ventas) {
        List<VentaResponse> respuesta = new ArrayList<>();
        for (Venta venta : ventas) {
            respuesta.add(toResponse(venta));
        }
        return respuesta;
    }

    private VentaResponse toResponse(Venta venta) {
        return toResponse(venta, false);
    }

    /* completo = con líneas y cuotas; el listado no las carga para no hacer una consulta por venta */
    private VentaResponse toResponse(Venta venta, boolean completo) {
        List<VentaResponse.Item> items = !completo ? List.of() : venta.getItems().stream()
                .map(i -> new VentaResponse.Item(i.getOrden(), i.getProductoId(), i.getCodigo(), i.getDescripcion(),
                        i.getUnidad(), i.getCantidad(), i.getValorUnitario(), i.getValorVenta(), i.getIgv()))
                .toList();
        List<VentaResponse.Cuota> cuotas = !completo ? List.of() : venta.getCuotas().stream()
                .map(c -> new VentaResponse.Cuota(c.getNumero(), c.getFechaVencimiento(), c.getMonto()))
                .toList();
        return new VentaResponse(
                venta.getId(),
                venta.getCliente().getId(),
                venta.getCliente().getDocumento(),
                venta.getCliente().getNombre(),
                venta.getTipoComprobante(),
                venta.getNumeroComprobante(),
                venta.getFecha(),
                venta.getMontoSinIgv(),
                venta.getIgv(),
                venta.getMontoTotal(),
                venta.getTasaAplicada(),
                venta.getEstado(),
                facturacionService.respuesta(venta),
                venta.getFormaPago(),
                venta.getObservaciones(),
                items.size(),
                items,
                cuotas,
                completo ? MontoEnLetras.convertir(venta.getMontoTotal()) : null,
                venta.getEmitidaPor(),
                ComunicacionBajaResponse.de(venta.getBaja()));
    }
}
