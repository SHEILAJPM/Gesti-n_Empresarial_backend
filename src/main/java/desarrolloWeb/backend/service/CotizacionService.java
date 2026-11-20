package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.CotizacionDtos.ConvertirRequest;
import desarrolloWeb.backend.dto.CotizacionDtos.CotizacionRequest;
import desarrolloWeb.backend.dto.CotizacionDtos.CotizacionResponse;
import desarrolloWeb.backend.dto.CotizacionDtos.Linea;
import desarrolloWeb.backend.dto.CotizacionDtos.LineaResponse;
import desarrolloWeb.backend.dto.VentaRequest;
import desarrolloWeb.backend.dto.VentaResponse;
import desarrolloWeb.backend.entity.Cliente;
import desarrolloWeb.backend.entity.Cotizacion;
import desarrolloWeb.backend.entity.CotizacionItem;
import desarrolloWeb.backend.entity.FormaPago;
import desarrolloWeb.backend.entity.TipoComprobante;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.ClienteRepository;
import desarrolloWeb.backend.repository.CotizacionRepository;
import desarrolloWeb.backend.util.CalculadoraTributaria;
import desarrolloWeb.backend.util.ValidadorDocumento;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/* Cotizaciones (proformas): se arman con las mismas líneas que una venta y, si el cliente acepta,
   se convierten en boleta o factura con un clic. El stock se descuenta recién al convertir. */
@Service
public class CotizacionService {

    static final int VALIDEZ_MAXIMA_DIAS = 90;

    private final CotizacionRepository cotizacionRepository;
    private final ClienteRepository clienteRepository;
    private final ConfiguracionTributariaService configuracionService;
    private final VentaService ventaService;
    private final CalculadoraTributaria calculadora = new CalculadoraTributaria();
    private final ValidadorDocumento validador = new ValidadorDocumento();

    public CotizacionService(CotizacionRepository cotizacionRepository, ClienteRepository clienteRepository,
                             ConfiguracionTributariaService configuracionService, VentaService ventaService) {
        this.cotizacionRepository = cotizacionRepository;
        this.clienteRepository = clienteRepository;
        this.configuracionService = configuracionService;
        this.ventaService = ventaService;
    }

    @Transactional(readOnly = true)
    public List<CotizacionResponse> listar() {
        return cotizacionRepository.listarConCliente().stream().map(c -> respuesta(c, false)).toList();
    }

    @Transactional(readOnly = true)
    public CotizacionResponse obtener(Long id) {
        return respuesta(entidad(id), true);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'VENDEDOR')")
    @Transactional
    public CotizacionResponse crear(CotizacionRequest datos, String usuario) {
        Cotizacion c = new Cotizacion();
        c.setNumero(String.format("COT-%06d", cotizacionRepository.ultimoId() + 1));
        c.setFecha(hoy());
        c.setCreadaPor(usuario);
        c.setCreadaEn(LocalDateTime.now(PortalService.ZONA));
        aplicar(c, datos);
        return respuesta(cotizacionRepository.save(c), true);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'VENDEDOR')")
    @Transactional
    public CotizacionResponse actualizar(Long id, CotizacionRequest datos) {
        Cotizacion c = entidad(id);
        if (c.getEstado() == Cotizacion.Estado.CONVERTIDA || c.getEstado() == Cotizacion.Estado.RECHAZADA) {
            throw new ReglaNegocioException("La cotización ya está " + c.getEstado().name().toLowerCase() + ": crea una nueva");
        }
        aplicar(c, datos);
        return respuesta(c, true);
    }

    /* ENVIADA, ACEPTADA o RECHAZADA (CONVERTIDA solo se llega convirtiendo) */
    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'VENDEDOR')")
    @Transactional
    public CotizacionResponse cambiarEstado(Long id, Cotizacion.Estado estado) {
        Cotizacion c = entidad(id);
        if (estado == Cotizacion.Estado.CONVERTIDA || estado == Cotizacion.Estado.BORRADOR) {
            throw new IllegalArgumentException("Estado no permitido: usa «Convertir en venta»");
        }
        if (c.getEstado() == Cotizacion.Estado.CONVERTIDA) {
            throw new ReglaNegocioException("La cotización ya se convirtió en venta");
        }
        c.setEstado(estado);
        return respuesta(c, true);
    }

    /* Emite la boleta (DNI) o factura (RUC) con las líneas de la cotización. Valida el stock como cualquier venta. */
    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'VENDEDOR')")
    @Transactional
    public VentaResponse convertir(Long id, ConvertirRequest datos) {
        Cotizacion c = entidad(id);
        if (c.getEstado() == Cotizacion.Estado.CONVERTIDA) {
            throw new ReglaNegocioException("La cotización ya se convirtió en la venta #" + c.getVentaId());
        }
        if (c.getEstado() == Cotizacion.Estado.RECHAZADA) {
            throw new ReglaNegocioException("El cliente rechazó esta cotización");
        }
        if (c.getValidaHasta().isBefore(hoy())) {
            throw new ReglaNegocioException("La cotización venció el " + c.getValidaHasta()
                    + ": actualiza su vigencia (y los precios, si cambiaron) antes de convertirla");
        }
        TipoComprobante tipo = validador.tipoComprobantePara(c.getCliente().getDocumento());
        List<VentaRequest.Item> items = c.getItems().stream()
                .map(i -> new VentaRequest.Item(i.getProductoId(), i.getCodigo(), i.getDescripcion(), i.getUnidad(),
                        i.getCantidad(), i.getValorUnitario()))
                .toList();
        FormaPago forma = datos == null || datos.formaPago() == null ? FormaPago.CONTADO : datos.formaPago();
        VentaRequest pedido = new VentaRequest(c.getCliente().getDocumento(), ventaService.siguienteNumero(tipo), null,
                hoy(), items, forma, datos == null ? null : datos.cuotas(),
                recortar("Cotización " + c.getNumero() + (c.getObservaciones() == null ? "" : " · " + c.getObservaciones()), 250),
                datos == null ? null : datos.almacenId());
        VentaResponse venta = ventaService.registrar(pedido);
        c.setEstado(Cotizacion.Estado.CONVERTIDA);
        c.setVentaId(venta.id());
        return venta;
    }

    private void aplicar(Cotizacion c, CotizacionRequest datos) {
        Cliente cliente = clienteRepository.findByDocumento(datos.documentoCliente())
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe un cliente con documento " + datos.documentoCliente()
                        + ": regístralo primero en Clientes"));
        if (datos.validaHasta().isBefore(hoy())) {
            throw new IllegalArgumentException("La vigencia no puede terminar antes de hoy");
        }
        if (datos.validaHasta().isAfter(hoy().plusDays(VALIDEZ_MAXIMA_DIAS))) {
            throw new IllegalArgumentException("Una cotización puede valer hasta " + VALIDEZ_MAXIMA_DIAS + " días");
        }
        BigDecimal tasa = configuracionService.obtenerTasaVigente(ConfiguracionTributariaService.CODIGO_IGV);
        List<CotizacionItem> items = datos.items().stream().map(CotizacionService::item).toList();
        BigDecimal base = items.stream().map(CotizacionItem::getValorVenta).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (base.signum() <= 0) {
            throw new IllegalArgumentException("El total de la cotización debe ser mayor a cero");
        }
        c.setCliente(cliente);
        c.setValidaHasta(datos.validaHasta());
        c.setObservaciones(datos.observaciones() == null || datos.observaciones().isBlank() ? null : datos.observaciones().trim());
        c.setTasaAplicada(tasa);
        c.setMontoSinIgv(base.setScale(2, RoundingMode.HALF_UP));
        c.setIgv(calculadora.calcularIgv(base, tasa));
        c.setMontoTotal(calculadora.calcularTotal(base, tasa));
        c.reemplazarItems(items);
    }

    private static CotizacionItem item(Linea l) {
        CotizacionItem i = new CotizacionItem();
        i.setProductoId(l.productoId());
        i.setCodigo(l.codigo() == null || l.codigo().isBlank() ? null : l.codigo().trim());
        i.setDescripcion(l.descripcion().trim());
        i.setUnidad(l.unidad());
        i.setCantidad(l.cantidad().setScale(3, RoundingMode.HALF_UP));
        i.setValorUnitario(l.precio().setScale(2, RoundingMode.HALF_UP));
        i.setValorVenta(l.cantidad().multiply(l.precio()).setScale(2, RoundingMode.HALF_UP));
        return i;
    }

    private Cotizacion entidad(Long id) {
        return cotizacionRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("No existe la cotización " + id));
    }

    private CotizacionResponse respuesta(Cotizacion c, boolean completo) {
        boolean vencida = (c.getEstado() == Cotizacion.Estado.BORRADOR || c.getEstado() == Cotizacion.Estado.ENVIADA
                || c.getEstado() == Cotizacion.Estado.ACEPTADA) && c.getValidaHasta().isBefore(hoy());
        List<LineaResponse> items = !completo ? List.of() : c.getItems().stream()
                .map(i -> new LineaResponse(i.getOrden(), i.getProductoId(), i.getCodigo(), i.getDescripcion(), i.getUnidad(),
                        i.getCantidad(), i.getValorUnitario(), i.getValorVenta()))
                .toList();
        return new CotizacionResponse(c.getId(), c.getNumero(), c.getCliente().getId(), c.getCliente().getDocumento(),
                c.getCliente().getNombre(), c.getFecha(), c.getValidaHasta(), c.getEstado(), vencida, c.getObservaciones(),
                c.getMontoSinIgv(), c.getIgv(), c.getMontoTotal(), c.getTasaAplicada(), c.getCreadaPor(), c.getCreadaEn(),
                c.getVentaId(), completo ? items.size() : c.getItems().size(), items);
    }

    private static LocalDate hoy() {
        return LocalDate.now(PortalService.ZONA);
    }

    private static String recortar(String texto, int max) {
        return texto.length() <= max ? texto : texto.substring(0, max);
    }
}
