package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.CompraRequest;
import desarrolloWeb.backend.dto.CompraResponse;
import desarrolloWeb.backend.dto.CotizacionDtos.Linea;
import desarrolloWeb.backend.dto.CotizacionDtos.LineaResponse;
import desarrolloWeb.backend.dto.InventarioDtos;
import desarrolloWeb.backend.dto.InventarioDtos.MovimientoRequest;
import desarrolloWeb.backend.dto.InventarioDtos.Operacion;
import desarrolloWeb.backend.dto.OrdenCompraDtos.OrdenRequest;
import desarrolloWeb.backend.dto.OrdenCompraDtos.OrdenResponse;
import desarrolloWeb.backend.dto.OrdenCompraDtos.RecibirRequest;
import desarrolloWeb.backend.entity.MovimientoStock.Motivo;
import desarrolloWeb.backend.entity.OrdenCompra;
import desarrolloWeb.backend.entity.OrdenCompraItem;
import desarrolloWeb.backend.entity.Producto;
import desarrolloWeb.backend.entity.Proveedor;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.OrdenCompraRepository;
import desarrolloWeb.backend.repository.ProductoRepository;
import desarrolloWeb.backend.repository.ProveedorRepository;
import desarrolloWeb.backend.util.CalculadoraTributaria;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/* Órdenes de compra: Administración o Almacén la piden, Contabilidad (o el administrador) la aprueba y,
   cuando llega la mercadería con la factura, Administración la recibe: se registra la compra (crédito fiscal)
   y el ingreso al almacén elegido, vinculado a esa compra en el kárdex. */
@Service
public class OrdenCompraService {

    private final OrdenCompraRepository ordenRepository;
    private final ProveedorRepository proveedorRepository;
    private final ProductoRepository productoRepository;
    private final ConfiguracionTributariaService configuracionService;
    private final CompraService compraService;
    private final InventarioService inventarioService;
    private final CalculadoraTributaria calculadora = new CalculadoraTributaria();

    public OrdenCompraService(OrdenCompraRepository ordenRepository, ProveedorRepository proveedorRepository,
                              ProductoRepository productoRepository, ConfiguracionTributariaService configuracionService,
                              CompraService compraService, InventarioService inventarioService) {
        this.ordenRepository = ordenRepository;
        this.proveedorRepository = proveedorRepository;
        this.productoRepository = productoRepository;
        this.configuracionService = configuracionService;
        this.compraService = compraService;
        this.inventarioService = inventarioService;
    }

    @Transactional(readOnly = true)
    public List<OrdenResponse> listar() {
        return ordenRepository.listarConProveedor().stream().map(o -> respuesta(o, false)).toList();
    }

    @Transactional(readOnly = true)
    public OrdenResponse obtener(Long id) {
        return respuesta(entidad(id), true);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'ALMACEN')")
    @Transactional
    public OrdenResponse crear(OrdenRequest datos, String usuario) {
        OrdenCompra o = new OrdenCompra();
        o.setNumero(String.format("OC-%06d", ordenRepository.ultimoId() + 1));
        o.setFecha(hoy());
        o.setCreadaPor(usuario);
        o.setCreadaEn(ahora());
        aplicar(o, datos);
        return respuesta(ordenRepository.save(o), true);
    }

    /* Solo mientras está pendiente de aprobación */
    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'ALMACEN')")
    @Transactional
    public OrdenResponse actualizar(Long id, OrdenRequest datos) {
        OrdenCompra o = entidad(id);
        if (o.getEstado() != OrdenCompra.Estado.PENDIENTE) {
            throw new ReglaNegocioException("La orden ya está " + texto(o.getEstado()) + " y no se puede editar");
        }
        aplicar(o, datos);
        return respuesta(o, true);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'CONTABILIDAD')")
    @Transactional
    public OrdenResponse aprobar(Long id, String usuario) {
        OrdenCompra o = entidad(id);
        if (o.getEstado() != OrdenCompra.Estado.PENDIENTE) {
            throw new ReglaNegocioException("Solo se aprueba una orden pendiente; esta está " + texto(o.getEstado()));
        }
        if (usuario.equals(o.getCreadaPor())) {
            throw new ReglaNegocioException("Quien pidió la orden no puede aprobarla: la aprueba otra persona (control interno)");
        }
        o.setEstado(OrdenCompra.Estado.APROBADA);
        o.setAprobadaPor(usuario);
        o.setAprobadaEn(ahora());
        return respuesta(o, true);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'CONTABILIDAD')")
    @Transactional
    public OrdenResponse anular(Long id) {
        OrdenCompra o = entidad(id);
        if (o.getEstado() == OrdenCompra.Estado.RECIBIDA) {
            throw new ReglaNegocioException("La orden ya se recibió: la compra y el ingreso quedaron registrados");
        }
        o.setEstado(OrdenCompra.Estado.ANULADA);
        return respuesta(o, true);
    }

    /* Registra la factura de compra y el ingreso al almacén en una sola transacción */
    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION')")
    @Transactional
    public OrdenResponse recibir(Long id, RecibirRequest datos, String usuario) {
        OrdenCompra o = entidad(id);
        if (o.getEstado() != OrdenCompra.Estado.APROBADA) {
            throw new ReglaNegocioException(o.getEstado() == OrdenCompra.Estado.PENDIENTE
                    ? "La orden todavía no está aprobada" : "La orden ya está " + texto(o.getEstado()));
        }
        BigDecimal base = datos.montoSinIgv() != null ? datos.montoSinIgv() : o.getMontoSinIgv();
        CompraResponse compra = compraService.registrar(new CompraRequest(o.getProveedor().getRuc(), datos.numeroFactura(),
                base, datos.fechaFactura()), false);

        List<InventarioDtos.Linea> lineas = o.getItems().stream()
                .filter(i -> i.getProductoId() != null)
                .filter(i -> productoRepository.findById(i.getProductoId()).map(Producto::manejaStock).orElse(false))
                .map(i -> new InventarioDtos.Linea(i.getProductoId(), i.getCantidad(), i.getCostoUnitario()))
                .toList();
        if (!lineas.isEmpty()) {
            inventarioService.registrar(new MovimientoRequest(Operacion.ENTRADA, Motivo.COMPRA, compra.id(),
                    "OC " + o.getNumero() + " · " + datos.numeroFactura(), null, lineas, datos.almacenId(), null), usuario);
        }
        o.setEstado(OrdenCompra.Estado.RECIBIDA);
        o.setRecibidaPor(usuario);
        o.setRecibidaEn(ahora());
        o.setCompraId(compra.id());
        o.setAlmacenId(datos.almacenId());
        return respuesta(o, true);
    }

    private void aplicar(OrdenCompra o, OrdenRequest datos) {
        Proveedor proveedor = proveedorRepository.findByRuc(datos.rucProveedor())
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe un proveedor con RUC " + datos.rucProveedor()
                        + ": regístralo primero en Proveedores"));
        if (datos.fechaEntrega() != null && datos.fechaEntrega().isBefore(hoy())) {
            throw new IllegalArgumentException("La fecha de entrega no puede estar en el pasado");
        }
        BigDecimal tasa = configuracionService.obtenerTasaVigente(ConfiguracionTributariaService.CODIGO_IGV);
        List<OrdenCompraItem> items = datos.items().stream().map(OrdenCompraService::item).toList();
        BigDecimal base = items.stream().map(OrdenCompraItem::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (base.signum() <= 0) {
            throw new IllegalArgumentException("El total de la orden debe ser mayor a cero");
        }
        o.setProveedor(proveedor);
        o.setFechaEntrega(datos.fechaEntrega());
        o.setObservaciones(datos.observaciones() == null || datos.observaciones().isBlank() ? null : datos.observaciones().trim());
        o.setTasaAplicada(tasa);
        o.setMontoSinIgv(base.setScale(2, RoundingMode.HALF_UP));
        o.setIgv(calculadora.calcularIgv(base, tasa));
        o.setMontoTotal(calculadora.calcularTotal(base, tasa));
        o.reemplazarItems(items);
    }

    private static OrdenCompraItem item(Linea l) {
        OrdenCompraItem i = new OrdenCompraItem();
        i.setProductoId(l.productoId());
        i.setCodigo(l.codigo() == null || l.codigo().isBlank() ? null : l.codigo().trim());
        i.setDescripcion(l.descripcion().trim());
        i.setUnidad(l.unidad());
        i.setCantidad(l.cantidad().setScale(3, RoundingMode.HALF_UP));
        i.setCostoUnitario(l.precio().setScale(2, RoundingMode.HALF_UP));
        i.setSubtotal(l.cantidad().multiply(l.precio()).setScale(2, RoundingMode.HALF_UP));
        return i;
    }

    private OrdenCompra entidad(Long id) {
        return ordenRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("No existe la orden de compra " + id));
    }

    private OrdenResponse respuesta(OrdenCompra o, boolean completo) {
        boolean atrasada = o.getEstado() == OrdenCompra.Estado.APROBADA && o.getFechaEntrega() != null
                && o.getFechaEntrega().isBefore(hoy());
        List<LineaResponse> items = !completo ? List.of() : o.getItems().stream()
                .map(i -> new LineaResponse(i.getNumeroLinea(), i.getProductoId(), i.getCodigo(), i.getDescripcion(),
                        i.getUnidad(), i.getCantidad(), i.getCostoUnitario(), i.getSubtotal()))
                .toList();
        return new OrdenResponse(o.getId(), o.getNumero(), o.getProveedor().getId(), o.getProveedor().getRuc(),
                o.getProveedor().getRazonSocial(), o.getFecha(), o.getFechaEntrega(), o.getEstado(), atrasada,
                o.getObservaciones(), o.getMontoSinIgv(), o.getIgv(), o.getMontoTotal(), o.getCreadaPor(), o.getCreadaEn(),
                o.getAprobadaPor(), o.getAprobadaEn(), o.getRecibidaPor(), o.getRecibidaEn(), o.getCompraId(),
                o.getAlmacenId(), completo ? items.size() : o.getItems().size(), items);
    }

    private static String texto(OrdenCompra.Estado e) {
        return switch (e) {
            case PENDIENTE -> "pendiente";
            case APROBADA -> "aprobada";
            case RECIBIDA -> "recibida";
            case ANULADA -> "anulada";
        };
    }

    private static LocalDate hoy() {
        return LocalDate.now(PortalService.ZONA);
    }

    private static LocalDateTime ahora() {
        return LocalDateTime.now(PortalService.ZONA);
    }
}
