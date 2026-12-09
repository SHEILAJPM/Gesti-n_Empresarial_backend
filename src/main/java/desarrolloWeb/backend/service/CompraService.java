package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.CompraRequest;
import desarrolloWeb.backend.dto.CompraResponse;
import desarrolloWeb.backend.entity.Compra;
import desarrolloWeb.backend.entity.Proveedor;
import desarrolloWeb.backend.evento.EventosContables.CompraContabilizableEvent;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.CompraRepository;
import desarrolloWeb.backend.repository.MovimientoStockRepository;
import desarrolloWeb.backend.repository.PeriodoContableRepository;
import desarrolloWeb.backend.repository.PeriodoTributarioRepository;
import desarrolloWeb.backend.util.CalculadoraTributaria;
import desarrolloWeb.backend.util.HuellaOperacion;
import desarrolloWeb.backend.util.UsuarioActual;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class CompraService {

    private final CompraRepository compraRepository;
    private final ProveedorService proveedorService;
    private final PagoService pagoService;
    private final ConfiguracionTributariaService configuracionService;
    private final MovimientoStockRepository movimientoStockRepository;
    private final CalculadoraTributaria calculadora = new CalculadoraTributaria();
    @Autowired(required = false)
    private ApplicationEventPublisher eventPublisher;
    @Autowired(required = false)
    private IdempotenciaService idempotenciaService;
    @Autowired(required = false)
    private InventarioService inventarioService;
    @Autowired(required = false)
    private PeriodoContableRepository periodoContableRepository;
    @Autowired(required = false)
    private PeriodoTributarioRepository periodoTributarioRepository;

    public CompraService(CompraRepository compraRepository,
                         ProveedorService proveedorService,
                         PagoService pagoService,
                         ConfiguracionTributariaService configuracionService,
                         MovimientoStockRepository movimientoStockRepository) {
        this.compraRepository = compraRepository;
        this.proveedorService = proveedorService;
        this.pagoService = pagoService;
        this.configuracionService = configuracionService;
        this.movimientoStockRepository = movimientoStockRepository;
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'CONTABILIDAD')")
    @Transactional
    public CompraResponse registrar(CompraRequest request, boolean simularError) {
        return registrar(request, simularError, null);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'CONTABILIDAD')")
    @Transactional
    public CompraResponse registrar(CompraRequest request, boolean simularError, String clave) {
        if (clave == null || clave.isBlank()) return registrarInterno(request, simularError);
        String usuario = UsuarioActual.nombre();
        String huella = HuellaOperacion.calcular(request.ruc(), request.numeroComprobante(),
                request.montoSinIgv().setScale(2, RoundingMode.HALF_UP), request.fecha());
        Long previa = idempotenciaService.buscarRecurso(clave, usuario, huella, "COMPRA").orElse(null);
        if (previa != null) return buscarPorId(previa);
        idempotenciaService.reclamar(clave, usuario, huella, "COMPRA");
        CompraResponse creada = registrarInterno(request, simularError);
        idempotenciaService.completarRecurso(clave, usuario, "COMPRA", creada.id());
        return creada;
    }

    private CompraResponse registrarInterno(CompraRequest request, boolean simularError) {
        Proveedor proveedor = proveedorService.buscarPorRuc(request.ruc())
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe un proveedor con RUC " + request.ruc()));

        if (compraRepository.findByProveedorIdAndNumeroComprobante(
                proveedor.getId(), request.numeroComprobante()).isPresent()) {
            throw new ReglaNegocioException("El proveedor " + request.ruc()
                    + " ya tiene registrada la compra " + request.numeroComprobante());
        }

        BigDecimal tasa = configuracionService.obtenerTasaVigente(ConfiguracionTributariaService.CODIGO_IGV);
        BigDecimal base = request.montoSinIgv().setScale(2, RoundingMode.HALF_UP);

        Compra compra = new Compra();
        compra.setProveedor(proveedor);
        compra.setNumeroComprobante(request.numeroComprobante());
        compra.setFecha(request.fecha());
        compra.setMontoSinIgv(base);
        compra.setIgv(calculadora.calcularIgv(base, tasa));
        compra.setMontoTotal(calculadora.calcularTotal(base, tasa));
        compra.setTasaAplicada(tasa);

        Compra guardada = compraRepository.saveAndFlush(compra);

        if (simularError) {
            throw new RuntimeException("ERROR SIMULADO: la compra " + request.numeroComprobante()
                    + " se insertó, pero la transacción hará ROLLBACK");
        }

        pagoService.registrarProveedor(request.ruc(), "Compra " + request.numeroComprobante(),
                guardada.getMontoTotal(), request.fecha());

        if (eventPublisher != null) eventPublisher.publishEvent(new CompraContabilizableEvent(guardada.getId(),
                guardada.getNumeroComprobante(), guardada.getFecha(), guardada.getMontoSinIgv(), guardada.getIgv(),
                guardada.getMontoTotal(), guardada.getProveedor().getRuc(), desarrolloWeb.backend.util.UsuarioActual.nombre()));

        return toResponse(guardada);
    }

    @Transactional(readOnly = true)
    public List<CompraResponse> listarTodas() {
        return mapear(compraRepository.listarConProveedor());
    }

    @Transactional(readOnly = true)
    public List<CompraResponse> listarPorProveedor(Long proveedorId) {
        return mapear(compraRepository.buscarPorProveedor(proveedorId));
    }

    @Transactional(readOnly = true)
    public CompraResponse buscarPorId(Long id) {
        return toResponse(obtenerEntidad(id));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'CONTABILIDAD')")
    @Transactional
    public CompraResponse actualizar(Long id, CompraRequest request) {
        Compra compra = obtenerEntidad(id);
        if (request.version() != null && request.version() != compra.getVersion()) {
            throw new ReglaNegocioException("Esta compra fue modificada por otra persona. Recarga los datos y vuelve a aplicar tus cambios.");
        }
        throw new ReglaNegocioException("Las compras registradas no se sobrescriben. Anula el registro con su motivo y crea uno corregido; se conservarán el reverso y la auditoría.");
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'CONTABILIDAD')")
    @Transactional
    public CompraResponse anular(Long id, String motivo) {
        Compra compra = obtenerEntidad(id);
        if (compra.isAnulada()) throw new ReglaNegocioException("La compra " + compra.getNumeroComprobante() + " ya está anulada.");
        if (motivo == null || motivo.isBlank()) throw new IllegalArgumentException("El motivo de anulación es obligatorio");
        if (motivo.trim().length() > 300) throw new IllegalArgumentException("El motivo admite hasta 300 caracteres");
        validarPeriodoAbiertoParaReverso();

        pagoService.cancelarPagoProgramadoDeCompra(compra.getProveedor().getRuc(), compra.getNumeroComprobante());
        if (movimientoStockRepository.existsByCompraId(id)) {
            if (inventarioService == null) throw new IllegalStateException("No está disponible el módulo de inventario para revertir esta compra");
            inventarioService.revertirCompra(compra, UsuarioActual.nombre());
        }

        compra.setAnulada(true);
        compra.setAnuladaEn(LocalDateTime.now(PortalService.ZONA));
        compra.setAnuladaPor(UsuarioActual.nombre());
        compra.setMotivoAnulacion(motivo.trim());
        compra.setNumeroComprobanteActivo(null);
        if (eventPublisher != null) eventPublisher.publishEvent(new CompraContabilizableEvent(compra.getId(),
                compra.getNumeroComprobante(), LocalDate.now(PortalService.ZONA), compra.getMontoSinIgv(),
                compra.getIgv(), compra.getMontoTotal(), compra.getProveedor().getRuc(), UsuarioActual.nombre(), true));
        return toResponse(compra);
    }

    private void validarPeriodoAbiertoParaReverso() {
        LocalDate hoy = LocalDate.now(PortalService.ZONA);
        if (periodoContableRepository != null && periodoContableRepository.findByAnioAndMes(hoy.getYear(), hoy.getMonthValue())
                .map(p -> p.getEstado() == desarrolloWeb.backend.entity.PeriodoContable.Estado.CERRADO).orElse(false)) {
            throw new ReglaNegocioException("El periodo contable actual está cerrado; no se puede registrar el reverso.");
        }
        if (periodoTributarioRepository != null && periodoTributarioRepository.findByAnioAndMes(hoy.getYear(), hoy.getMonthValue())
                .map(p -> p.getEstado() == desarrolloWeb.backend.entity.PeriodoTributario.Estado.CERRADO || p.isRceConciliado())
                .orElse(false)) {
            throw new ReglaNegocioException("El periodo tributario actual está cerrado o conciliado; no se puede registrar el reverso.");
        }
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'ADMINISTRACION', 'CONTABILIDAD')")
    @Transactional
    public void eliminar(Long id) {
        if (id != null) {
            anular(id, "Anulación registrada por usuario");
            return;
        }
        Compra compra = obtenerEntidad(id);
        // El kárdex la cita como origen del ingreso: borrarla dejaría ese stock sin respaldo
        if (movimientoStockRepository.existsByCompraId(id)) {
            throw new ReglaNegocioException("La compra " + compra.getNumeroComprobante()
                    + " ya ingresó mercadería al almacén: no se puede eliminar. Si hubo un error, regístralo con una salida en Inventario.");
        }
        compraRepository.delete(compra);
    }

    @Transactional(readOnly = true)
    public List<CompraResponse> listarPorPeriodo(LocalDate desde, LocalDate hasta) {
        validarPeriodo(desde, hasta);
        return mapear(compraRepository.buscarPorPeriodo(desde, hasta));
    }

    @Transactional(readOnly = true)
    public BigDecimal calcularTotalIgvPeriodo(LocalDate desde, LocalDate hasta) {
        validarPeriodo(desde, hasta);
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (Compra compra : compraRepository.buscarPorPeriodo(desde, hasta)) {
            total = total.add(compra.getIgv());
        }
        for (Compra anulada : compraRepository.buscarAnuladasPorFecha(desde.atStartOfDay(), hasta.plusDays(1).atStartOfDay())) {
            total = total.subtract(anulada.getIgv());
        }
        return total;
    }

    private Compra obtenerEntidad(Long id) {
        return compraRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe una compra con id " + id));
    }

    private void validarPeriodo(LocalDate desde, LocalDate hasta) {
        if (desde.isAfter(hasta)) {
            throw new IllegalArgumentException("La fecha 'desde' no puede ser posterior a 'hasta'");
        }
    }

    private List<CompraResponse> mapear(List<Compra> compras) {
        List<CompraResponse> respuesta = new ArrayList<>();
        for (Compra compra : compras) {
            respuesta.add(toResponse(compra));
        }
        return respuesta;
    }

    private CompraResponse toResponse(Compra compra) {
        return new CompraResponse(
                compra.getId(),
                compra.getProveedor().getId(),
                compra.getProveedor().getRuc(),
                compra.getProveedor().getRazonSocial(),
                compra.getNumeroComprobante(),
                compra.getFecha(),
                compra.getMontoSinIgv(),
                compra.getIgv(),
                compra.getMontoTotal(),
                compra.getTasaAplicada(),
                compra.getVersion(), compra.isAnulada(), compra.getAnuladaEn(), compra.getMotivoAnulacion());
    }
}
