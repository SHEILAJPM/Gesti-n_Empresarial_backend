package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.AsientoDtos.CrearRequest;
import desarrolloWeb.backend.dto.AsientoDtos.LineaRequest;
import desarrolloWeb.backend.dto.AsientoDtos.LineaResponse;
import desarrolloWeb.backend.dto.AsientoDtos.Response;
import desarrolloWeb.backend.entity.Asiento;
import desarrolloWeb.backend.entity.AsientoLinea;
import desarrolloWeb.backend.entity.CentroCosto;
import desarrolloWeb.backend.entity.Diario;
import desarrolloWeb.backend.entity.PeriodoContable;
import desarrolloWeb.backend.entity.PlanCuenta;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.AsientoRepository;
import desarrolloWeb.backend.repository.CentroCostoRepository;
import desarrolloWeb.backend.repository.DiarioRepository;
import desarrolloWeb.backend.repository.PeriodoContableRepository;
import desarrolloWeb.backend.repository.PlanCuentaRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class AsientoService {
    private final AsientoRepository asientoRepository;
    private final PeriodoContableRepository periodoRepository;
    private final DiarioRepository diarioRepository;
    private final PlanCuentaRepository cuentaRepository;
    private final CentroCostoRepository centroCostoRepository;
    private final Clock reloj;

    @Autowired
    public AsientoService(AsientoRepository asientoRepository, PeriodoContableRepository periodoRepository,
                          DiarioRepository diarioRepository, PlanCuentaRepository cuentaRepository,
                          CentroCostoRepository centroCostoRepository) {
        this(asientoRepository, periodoRepository, diarioRepository, cuentaRepository, centroCostoRepository,
                Clock.system(PortalService.ZONA));
    }

    AsientoService(AsientoRepository asientoRepository, PeriodoContableRepository periodoRepository,
                   DiarioRepository diarioRepository, PlanCuentaRepository cuentaRepository,
                   CentroCostoRepository centroCostoRepository, Clock reloj) {
        this.asientoRepository = asientoRepository;
        this.periodoRepository = periodoRepository;
        this.diarioRepository = diarioRepository;
        this.cuentaRepository = cuentaRepository;
        this.centroCostoRepository = centroCostoRepository;
        this.reloj = reloj;
    }

    @Transactional
    public Response contabilizar(CrearRequest request, String usuario) {
        validarFecha(request.fecha());
        if (request.origenId() != null
                && asientoRepository.existsByOrigenTipoAndOrigenId(request.origenTipo(), request.origenId())) {
            throw new ReglaNegocioException("El evento ya tiene un asiento contable registrado");
        }
        PeriodoContable periodo = obtenerPeriodoAbierto(request.fecha());
        Diario diario = diarioRepository.findById(request.diarioId())
                .filter(Diario::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe un diario contable activo"));

        Asiento asiento = new Asiento();
        asiento.setNumeroAsiento("AC-" + request.fecha().getYear() + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        asiento.setFecha(request.fecha());
        asiento.setPeriodo(periodo);
        asiento.setDiario(diario);
        asiento.setGlosa(request.glosa().trim());
        asiento.setOrigenTipo(request.origenTipo().trim().toUpperCase());
        asiento.setOrigenId(request.origenId());
        asiento.setMoneda(request.moneda());
        asiento.setTipoCambio(request.tipoCambio().setScale(4, RoundingMode.HALF_UP));
        asiento.setCreadoPor(usuario);
        asiento.setCreadoEn(LocalDateTime.now(reloj));

        BigDecimal debe = BigDecimal.ZERO.setScale(2);
        BigDecimal haber = BigDecimal.ZERO.setScale(2);
        for (LineaRequest requestLinea : request.lineas()) {
            BigDecimal montoDebe = redondear(requestLinea.debe());
            BigDecimal montoHaber = redondear(requestLinea.haber());
            if (montoDebe.signum() < 0 || montoHaber.signum() < 0
                    || (montoDebe.signum() > 0 && montoHaber.signum() > 0)
                    || (montoDebe.signum() == 0 && montoHaber.signum() == 0)) {
                throw new ReglaNegocioException("Cada línea debe tener un único importe positivo en debe o haber");
            }
            PlanCuenta cuenta = cuentaRepository.findById(requestLinea.cuentaId())
                    .filter(PlanCuenta::isActivo)
                    .filter(PlanCuenta::isAceptaMovimiento)
                    .orElseThrow(() -> new ReglaNegocioException("La cuenta indicada no acepta movimientos"));
            CentroCosto centroCosto = requestLinea.centroCostoId() == null ? null
                    : centroCostoRepository.findById(requestLinea.centroCostoId())
                    .filter(CentroCosto::isActivo)
                    .orElseThrow(() -> new RecursoNoEncontradoException("No existe un centro de costo activo"));
            if (cuenta.isRequiereCentroCosto() && centroCosto == null) {
                throw new ReglaNegocioException("La cuenta " + cuenta.getCodigo() + " requiere centro de costo");
            }

            AsientoLinea linea = new AsientoLinea();
            linea.setCuenta(cuenta);
            linea.setCentroCosto(centroCosto);
            linea.setGlosa(limpiar(requestLinea.glosa()));
            linea.setDebe(montoDebe);
            linea.setHaber(montoHaber);
            linea.setDocumentoTercero(limpiar(requestLinea.documentoTercero()));
            linea.setComprobanteRef(limpiar(requestLinea.comprobanteRef()));
            asiento.agregarLinea(linea);
            debe = debe.add(montoDebe);
            haber = haber.add(montoHaber);
        }
        if (debe.signum() <= 0 || debe.compareTo(haber) != 0) {
            throw new ReglaNegocioException("El asiento no cuadra: debe y haber deben ser iguales y mayores que cero");
        }
        asiento.setTotalDebe(debe);
        asiento.setTotalHaber(haber);
        return response(asientoRepository.saveAndFlush(asiento));
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'CONTABILIDAD')")
    public Response reversar(Long asientoId, LocalDate fecha, String glosa, String usuario) {
        Asiento original = asientoRepository.buscarParaActualizar(asientoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el asiento " + asientoId));
        if (original.getEstado() != Asiento.Estado.CONTABILIZADO) {
            throw new ReglaNegocioException("Solo se puede reversar un asiento contabilizado");
        }
        if (asientoRepository.existsByReversoDeId(original.getId())) {
            throw new ReglaNegocioException("El asiento ya tiene un reverso registrado");
        }
        PeriodoContable periodo = obtenerPeriodoAbierto(fecha);
        Asiento reverso = new Asiento();
        reverso.setNumeroAsiento("RV-" + fecha.getYear() + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        reverso.setFecha(fecha);
        reverso.setPeriodo(periodo);
        reverso.setDiario(original.getDiario());
        reverso.setGlosa(glosa.trim());
        reverso.setOrigenTipo("REVERSO");
        reverso.setOrigenId(original.getId());
        reverso.setReversoDeId(original.getId());
        reverso.setMoneda(original.getMoneda());
        reverso.setTipoCambio(original.getTipoCambio());
        reverso.setTotalDebe(original.getTotalHaber());
        reverso.setTotalHaber(original.getTotalDebe());
        reverso.setCreadoPor(usuario);
        reverso.setCreadoEn(LocalDateTime.now(reloj));
        for (AsientoLinea lineaOriginal : original.getLineas()) {
            AsientoLinea linea = new AsientoLinea();
            linea.setCuenta(lineaOriginal.getCuenta());
            linea.setCentroCosto(lineaOriginal.getCentroCosto());
            linea.setGlosa(lineaOriginal.getGlosa());
            linea.setDebe(lineaOriginal.getHaber());
            linea.setHaber(lineaOriginal.getDebe());
            linea.setDocumentoTercero(lineaOriginal.getDocumentoTercero());
            linea.setComprobanteRef(lineaOriginal.getComprobanteRef());
            reverso.agregarLinea(linea);
        }
        Response respuesta = response(asientoRepository.saveAndFlush(reverso));
        original.setEstado(Asiento.Estado.REVERTIDO);
        return respuesta;
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'CONTABILIDAD')")
    public PeriodoContable cerrarPeriodo(int anio, int mes, String observacion, String usuario) {
        PeriodoContable periodo = periodoRepository.buscarParaActualizar(anio, mes)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el periodo contable indicado"));
        if (periodo.getEstado() == PeriodoContable.Estado.CERRADO) {
            throw new ReglaNegocioException("El periodo ya está cerrado");
        }
        periodo.setEstado(PeriodoContable.Estado.CERRADO);
        periodo.setCerradoPor(usuario);
        periodo.setCerradoEn(LocalDateTime.now(reloj));
        periodo.setObservacion(limpiar(observacion));
        return periodoRepository.save(periodo);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public PeriodoContable reabrirPeriodo(int anio, int mes, String usuario) {
        PeriodoContable periodo = periodoRepository.buscarParaActualizar(anio, mes)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el periodo contable indicado"));
        if (periodo.getEstado() != PeriodoContable.Estado.CERRADO) {
            throw new ReglaNegocioException("El periodo no está cerrado");
        }
        periodo.setEstado(PeriodoContable.Estado.ABIERTO);
        periodo.setReabiertoPor(usuario);
        periodo.setReabiertoEn(LocalDateTime.now(reloj));
        return periodoRepository.save(periodo);
    }

    private PeriodoContable obtenerPeriodoAbierto(LocalDate fecha) {
        validarFecha(fecha);
        PeriodoContable periodo = periodoRepository.buscarParaActualizar(fecha.getYear(), fecha.getMonthValue())
                .orElseGet(() -> {
                    PeriodoContable nuevo = new PeriodoContable();
                    nuevo.setAnio(fecha.getYear());
                    nuevo.setMes(fecha.getMonthValue());
                    nuevo.setEstado(PeriodoContable.Estado.ABIERTO);
                    return periodoRepository.saveAndFlush(nuevo);
                });
        if (periodo.getEstado() != PeriodoContable.Estado.ABIERTO) {
            throw new ReglaNegocioException("El periodo contable está cerrado");
        }
        return periodo;
    }

    private static void validarFecha(LocalDate fecha) {
        if (fecha == null) throw new ReglaNegocioException("La fecha contable es obligatoria");
    }

    private static BigDecimal redondear(BigDecimal valor) {
        if (valor == null) throw new ReglaNegocioException("Los importes de las líneas son obligatorios");
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    private static String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private static Response response(Asiento asiento) {
        List<LineaResponse> lineas = asiento.getLineas().stream().map(l -> new LineaResponse(l.getOrden(),
                l.getCuenta().getCodigo(), l.getCuenta().getNombre(),
                l.getCentroCosto() == null ? null : l.getCentroCosto().getCodigo(), l.getGlosa(), l.getDebe(), l.getHaber(),
                l.getDocumentoTercero(), l.getComprobanteRef())).toList();
        return new Response(asiento.getId(), asiento.getNumeroAsiento(), asiento.getFecha(),
                asiento.getPeriodo().getAnio(), asiento.getPeriodo().getMes(), asiento.getDiario().getCodigo(),
                asiento.getGlosa(), asiento.getOrigenTipo(), asiento.getOrigenId(), asiento.getEstado(),
                asiento.getReversoDeId(), asiento.getMoneda(), asiento.getTipoCambio(), asiento.getTotalDebe(),
                asiento.getTotalHaber(), asiento.getCreadoPor(), asiento.getCreadoEn(), lineas);
    }
}
