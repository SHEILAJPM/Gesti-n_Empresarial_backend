package desarrolloWeb.backend.service;

import desarrolloWeb.backend.entity.Pago;
import desarrolloWeb.backend.entity.Proveedor;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.evento.EventosContables.PagoContabilizableEvent;
import desarrolloWeb.backend.repository.PagoRepository;
import desarrolloWeb.backend.service.ParametroNormativoService;
import desarrolloWeb.backend.util.UsuarioActual;
import desarrolloWeb.backend.util.HuellaOperacion;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class PagoService {

    private final PersonalService personalService;
    private final ProveedorService proveedorService;
    private final PagoRepository pagoRepository;
    private final List<Pago> pagos = new ArrayList<>();
    private final AtomicLong contadorId = new AtomicLong(0);
    @Autowired(required = false)
    private ParametroNormativoService parametros;
    @Autowired(required = false)
    private ApplicationEventPublisher eventPublisher;
    @Autowired(required = false)
    private IdempotenciaService idempotenciaService;

    @Autowired
    public PagoService(PersonalService personalService, ProveedorService proveedorService,
                       PagoRepository pagoRepository) {
        this.personalService = personalService;
        this.proveedorService = proveedorService;
        this.pagoRepository = pagoRepository;
    }

    /** Constructor para uso aislado del servicio, por ejemplo en pruebas unitarias. */
    public PagoService(PersonalService personalService, ProveedorService proveedorService) {
        this.personalService = personalService;
        this.proveedorService = proveedorService;
        this.pagoRepository = null;
    }

    @Transactional
    public Pago registrar(String documentoIdentidad, String concepto, BigDecimal monto, LocalDate fechaProgramada) {
        validarDatos(concepto, monto, fechaProgramada);
        Trabajador trabajador = personalService.buscarPorDocumento(documentoIdentidad)
                .orElseThrow(() -> new NoSuchElementException(
                        "No existe un trabajador con documento " + documentoIdentidad));

        Pago pago = new Pago();
        pago.setTipoBeneficiario("TRABAJADOR");
        pago.setTrabajador(trabajador);
        pago.setConcepto(concepto);
        pago.setMonto(monto);
        pago.setFechaProgramada(fechaProgramada);
        pago.setEstado("PENDIENTE");
        prepararAprobacion(pago);

        return guardar(pago);
    }

    @Transactional
    public Pago registrarProveedor(String ruc, String concepto, BigDecimal monto, LocalDate fechaProgramada) {
        validarDatos(concepto, monto, fechaProgramada);
        Proveedor proveedor = proveedorService.buscarPorRuc(ruc)
                .orElseThrow(() -> new NoSuchElementException("No existe un proveedor con RUC " + ruc));

        Pago pago = new Pago();
        pago.setTipoBeneficiario("PROVEEDOR");
        pago.setProveedor(proveedor);
        pago.setConcepto(concepto);
        pago.setMonto(monto);
        pago.setFechaProgramada(fechaProgramada);
        pago.setEstado("PENDIENTE");
        prepararAprobacion(pago);

        return guardar(pago);
    }

    private Pago guardar(Pago pago) {
        if (pagoRepository != null) {
            return pagoRepository.save(pago);
        }
        pago.setId(contadorId.incrementAndGet());
        pagos.add(pago);
        return pago;
    }

    public Pago registrar(String tipoBeneficiario, String documentoIdentidad, String rucProveedor,
                          String concepto, BigDecimal monto, LocalDate fechaProgramada) {
        return registrar(tipoBeneficiario, documentoIdentidad, rucProveedor, concepto, monto, fechaProgramada, null);
    }

    @Transactional
    public Pago registrar(String tipoBeneficiario, String documentoIdentidad, String rucProveedor,
                          String concepto, BigDecimal monto, LocalDate fechaProgramada, String clave) {
        if (clave == null || clave.isBlank()) {
            return registrarSinClave(tipoBeneficiario, documentoIdentidad, rucProveedor, concepto, monto, fechaProgramada);
        }
        String tipo = tipoBeneficiario == null || tipoBeneficiario.isBlank()
                ? (rucProveedor != null && !rucProveedor.isBlank() ? "PROVEEDOR" : "TRABAJADOR")
                : tipoBeneficiario.trim().toUpperCase();
        String usuario = UsuarioActual.nombre();
        String huella = HuellaOperacion.calcular(tipo, documentoIdentidad, rucProveedor, concepto,
                monto == null ? null : monto.setScale(2, java.math.RoundingMode.HALF_UP), fechaProgramada);
        Long previa = idempotenciaService.buscarRecurso(clave, usuario, huella, "PAGO").orElse(null);
        if (previa != null) return buscarPorId(previa).orElseThrow();
        idempotenciaService.reclamar(clave, usuario, huella, "PAGO");
        Pago creado = registrarSinClave(tipo, documentoIdentidad, rucProveedor, concepto, monto, fechaProgramada);
        idempotenciaService.completarRecurso(clave, usuario, "PAGO", creado.getId());
        return creado;
    }

    private Pago registrarSinClave(String tipoBeneficiario, String documentoIdentidad, String rucProveedor,
                                   String concepto, BigDecimal monto, LocalDate fechaProgramada) {
        if (tipoBeneficiario == null || tipoBeneficiario.isBlank()) {
            tipoBeneficiario = rucProveedor != null && !rucProveedor.isBlank()
                    ? "PROVEEDOR" : "TRABAJADOR";
        }

        return switch (tipoBeneficiario.trim().toUpperCase()) {
            case "TRABAJADOR" -> registrar(documentoIdentidad, concepto, monto, fechaProgramada);
            case "PROVEEDOR" -> registrarProveedor(rucProveedor, concepto, monto, fechaProgramada);
            default -> throw new IllegalArgumentException(
                    "El tipo de beneficiario debe ser TRABAJADOR o PROVEEDOR");
        };
    }

    private void validarDatos(String concepto, BigDecimal monto, LocalDate fechaProgramada) {
        if (concepto == null || concepto.isBlank()) {
            throw new IllegalArgumentException("El concepto del pago es obligatorio");
        }
        if (monto == null || monto.signum() <= 0) {
            throw new IllegalArgumentException("El monto debe ser mayor que cero");
        }
        if (fechaProgramada == null) {
            throw new IllegalArgumentException("La fecha programada es obligatoria");
        }
    }

    private void prepararAprobacion(Pago pago) {
        String actor = UsuarioActual.nombre();
        pago.setCreadoPor(actor);
        if (parametros != null) {
            BigDecimal umbral;
            try { umbral = new BigDecimal(parametros.obtenerValor("SEGURIDAD_MONTO_DOBLE_APROBACION", LocalDate.now())); }
            catch (RuntimeException ex) { throw new IllegalStateException("Configura el umbral vigente de doble aprobación de pagos"); }
            if (pago.getMonto().compareTo(umbral) >= 0) pago.setEstado("PENDIENTE_APROBACION");
        }
    }

    @Transactional
    public Pago marcarComoPagado(Long id) {
        return ejecutar(id, UsuarioActual.nombre());
    }

    @Transactional
    public Pago aprobar(Long id, String actor) {
        Pago pago = pagoRepository != null ? pagoRepository.buscarParaActualizar(id).orElseThrow(() ->
                new NoSuchElementException("No existe un pago con id " + id)) : buscarPorId(id).orElseThrow();
        if (!"PENDIENTE_APROBACION".equals(pago.getEstado())) {
            throw new IllegalStateException("El pago no está pendiente de aprobación");
        }
        if (actor == null || actor.equalsIgnoreCase(pago.getCreadoPor())) {
            throw new AccessDeniedException("Quien registra el pago no puede aprobarlo");
        }
        pago.setAprobadoPor(actor);
        pago.setAprobadoEn(LocalDateTime.now());
        pago.setEstado("PENDIENTE_EJECUCION");
        return pagoRepository == null ? pago : pagoRepository.save(pago);
    }

    @Transactional
    public Pago ejecutar(Long id, String actor) {
        Optional<Pago> encontrado = pagoRepository != null ? pagoRepository.buscarParaActualizar(id) : buscarPorId(id);
        Pago pago = encontrado
                .orElseThrow(() -> new NoSuchElementException("No existe un pago con id " + id));

        if ("PAGADO".equals(pago.getEstado())) {
            throw new IllegalStateException("El pago " + id + " ya estaba marcado como pagado");
        }
        if ("PENDIENTE_APROBACION".equals(pago.getEstado())) {
            throw new IllegalStateException("El pago requiere aprobación antes de ejecutarse");
        }
        if ("PENDIENTE_EJECUCION".equals(pago.getEstado())) {
            if (actor == null || actor.equalsIgnoreCase(pago.getCreadoPor()) || actor.equalsIgnoreCase(pago.getAprobadoPor())) {
                throw new AccessDeniedException("La ejecución debe realizarla una persona distinta de quien creó y aprobó el pago");
            }
        }

        pago.setEstado("PAGADO");
        pago.setFechaPago(LocalDateTime.now());
        pago.setEjecutadoPor(actor);
        pago.setEjecutadoEn(LocalDateTime.now());
        Pago guardado = pagoRepository == null ? pago : pagoRepository.save(pago);
        if (eventPublisher != null && guardado.getId() != null) {
            String documento = guardado.getProveedor() != null ? guardado.getProveedor().getRuc()
                    : guardado.getTrabajador() != null ? guardado.getTrabajador().getDocumentoIdentidad() : null;
            eventPublisher.publishEvent(new PagoContabilizableEvent(guardado.getId(), guardado.getTipoBeneficiario(),
                    documento, guardado.getConcepto(), guardado.getFechaPago().toLocalDate(), guardado.getMonto(),
                    desarrolloWeb.backend.util.UsuarioActual.nombre()));
        }
        return guardado;
    }

    @Transactional
    public void cancelarPagoProgramadoDeCompra(String rucProveedor, String numeroComprobante) {
        if (pagoRepository == null) return;
        String concepto = "Compra " + numeroComprobante;
        for (Pago pago : pagoRepository.findByProveedor_Id(
                proveedorService.buscarPorRuc(rucProveedor).map(Proveedor::getId).orElse(null))) {
            if (!concepto.equals(pago.getConcepto()) || "CANCELADO".equals(pago.getEstado())) continue;
            if ("PAGADO".equals(pago.getEstado())) {
                throw new IllegalStateException("No se puede anular la compra: el pago al proveedor ya fue ejecutado.");
            }
            pago.setEstado("CANCELADO");
            pagoRepository.save(pago);
        }
    }

    public Optional<Pago> buscarPorId(Long id) {
        if (pagoRepository != null) {
            return pagoRepository.findById(id);
        }
        return pagos.stream()
                .filter(p -> p.getId().equals(id))
                .findFirst();
    }

    public List<Pago> listarTodos() {
        if (pagoRepository != null) {
            return pagoRepository.findAll();
        }
        return List.copyOf(pagos);
    }

    public List<Pago> listarPendientes() {
        if (pagoRepository != null) {
            return pagoRepository.findByEstado("PENDIENTE");
        }
        return pagos.stream()
                .filter(p -> "PENDIENTE".equals(p.getEstado()))
                .toList();
    }

    public List<Pago> listarPorTrabajador(Long trabajadorId) {
        if (pagoRepository != null) {
            return pagoRepository.findByTrabajador_Id(trabajadorId);
        }
        return pagos.stream()
                .filter(p -> trabajadorId.equals(p.getTrabajadorId()))
                .toList();
    }

    public List<Pago> listarPorProveedor(Long proveedorId) {
        if (pagoRepository != null) {
            return pagoRepository.findByProveedor_Id(proveedorId);
        }
        return pagos.stream()
                .filter(p -> proveedorId.equals(p.getProveedorId()))
                .toList();
    }
}
