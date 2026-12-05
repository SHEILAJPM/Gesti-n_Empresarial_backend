package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.NominaDtos.AcuerdoRequest;
import desarrolloWeb.backend.dto.NominaDtos.AcuerdoResponse;
import desarrolloWeb.backend.entity.AcuerdoVacacional;
import desarrolloWeb.backend.entity.EstadoPlanilla;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.AcuerdoVacacionalRepository;
import desarrolloWeb.backend.repository.PlanillaRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.util.CalculadoraPlanilla;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/* Reducción de vacaciones (D. Leg. 1405 y su reglamento D.S. 013-2019-TR):
   - Por acuerdo escrito, el trabajador puede reducir sus 30 días de un periodo hasta a 15 (máximo 15 días reducidos).
   - Los días reducidos salen de los 15 que se pueden fraccionar: reducidos + días tomados en partes cortas ≤ 15.
   - Recibe una compensación de sueldo / 30 por cada día, que se paga en la planilla del mes indicado y es remuneración
     (paga pensión, EsSalud y renta). */
@Service
public class AcuerdoVacacionalService {

    private final AcuerdoVacacionalRepository acuerdoRepository;
    private final TrabajadorRepository trabajadorRepository;
    private final VacacionesService vacacionesService;
    private final PlanillaRepository planillaRepository;

    public AcuerdoVacacionalService(AcuerdoVacacionalRepository acuerdoRepository, TrabajadorRepository trabajadorRepository,
                                    VacacionesService vacacionesService, PlanillaRepository planillaRepository) {
        this.acuerdoRepository = acuerdoRepository;
        this.trabajadorRepository = trabajadorRepository;
        this.vacacionesService = vacacionesService;
        this.planillaRepository = planillaRepository;
    }

    @Transactional(readOnly = true)
    public List<AcuerdoResponse> listar() {
        List<AcuerdoVacacional> lista = acuerdoRepository.findAllByOrderByRegistradoEnDesc();
        Map<Long, Trabajador> trabajadores = trabajadorRepository.findAllById(
                lista.stream().map(AcuerdoVacacional::getTrabajadorId).distinct().toList()).stream()
                .collect(Collectors.toMap(Trabajador::getId, Function.identity()));
        return lista.stream().map(a -> toResponse(a, trabajadores.get(a.getTrabajadorId()))).toList();
    }

    @Transactional
    public AcuerdoResponse registrar(AcuerdoRequest datos, String usuario) {
        Trabajador t = trabajadorRepository.findById(datos.trabajadorId())
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el trabajador " + datos.trabajadorId()));
        if (!t.estaActivo()) {
            throw new ReglaNegocioException(t.getNombres() + " está cesado: sus vacaciones pendientes van en la liquidación");
        }
        if (t.getSueldo() == null || t.getFechaIngreso() == null) {
            throw new ReglaNegocioException("La ficha de " + t.getNombres() + " no tiene sueldo o fecha de ingreso");
        }
        VacacionesService.Periodo periodo = vacacionesService.resumen(t).periodos().stream()
                .filter(p -> p.desde().equals(datos.periodoDesde())).findFirst()
                .orElseThrow(() -> new ReglaNegocioException("El periodo debe empezar en un aniversario del ingreso ("
                        + t.getFechaIngreso().getDayOfMonth() + "/" + t.getFechaIngreso().getMonthValue() + ")"));
        switch (periodo.estado()) {
            case VENCIDO -> throw new ReglaNegocioException("El plazo de ese periodo ya venció: corresponde la indemnización vacacional, no una reducción");
            case SIN_RECORD -> throw new ReglaNegocioException("En ese periodo no cumplió el récord vacacional: no generó vacaciones");
            case GOZADO, PROGRAMADO -> throw new ReglaNegocioException("Los días de ese periodo ya están gozados o programados");
            default -> { }
        }
        int dias = datos.dias();
        if (periodo.reducidos() + dias > VacacionesService.MAXIMO_FRACCIONADO) {
            throw new ReglaNegocioException("En ese periodo ya se redujeron " + periodo.reducidos()
                    + " días; la ley permite reducir hasta 15 (debe gozar al menos 15)");
        }
        if (periodo.reducidos() + periodo.fraccionados() + dias > VacacionesService.MAXIMO_FRACCIONADO) {
            throw new ReglaNegocioException("Ya tomó " + periodo.fraccionados() + " días en partes cortas: los días reducidos "
                    + "salen de los mismos 15 que se pueden fraccionar");
        }
        if (dias > periodo.saldo()) {
            throw new ReglaNegocioException("Solo quedan " + periodo.saldo() + " días libres en ese periodo");
        }
        validarMesAbierto(datos.fechaPago());

        AcuerdoVacacional a = new AcuerdoVacacional();
        a.setTrabajadorId(t.getId());
        a.setPeriodoDesde(periodo.desde());
        a.setDias(dias);
        a.setReferencia(datos.referencia().trim());
        a.setFechaPago(datos.fechaPago());
        a.setSueldoBase(t.getSueldo());
        a.setCompensacion(CalculadoraPlanilla.descuentoDias(t.getSueldo(), dias));
        a.setRegistradoPor(usuario);
        a.setRegistradoEn(LocalDateTime.now());
        return toResponse(acuerdoRepository.save(a), t);
    }

    @Transactional
    public AcuerdoResponse anular(Long id) {
        AcuerdoVacacional a = acuerdoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el acuerdo " + id));
        if (a.isAnulado()) {
            throw new ReglaNegocioException("El acuerdo ya está anulado");
        }
        validarMesAbierto(a.getFechaPago());
        a.setAnulado(true);
        return toResponse(a, trabajadorRepository.findById(a.getTrabajadorId()).orElse(null));
    }

    /* Compensaciones que se pagan en la planilla de ese mes */
    @Transactional(readOnly = true)
    public BigDecimal compensacionDelMes(Long trabajadorId, YearMonth periodo) {
        return acuerdoRepository.findByTrabajadorIdAndAnuladoFalseAndFechaPagoBetween(trabajadorId, periodo.atDay(1),
                        periodo.atEndOfMonth()).stream()
                .map(AcuerdoVacacional::getCompensacion).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void validarMesAbierto(LocalDate fecha) {
        planillaRepository.findByAnioAndMes(fecha.getYear(), fecha.getMonthValue())
                .filter(p -> p.getEstado() == EstadoPlanilla.APROBADA)
                .ifPresent(p -> {
                    throw new ReglaNegocioException("La planilla de " + PlanillaService.nombrePeriodo(YearMonth.from(fecha))
                            + " ya fue aprobada: elige otra fecha de pago");
                });
    }

    private static AcuerdoResponse toResponse(AcuerdoVacacional a, Trabajador t) {
        return new AcuerdoResponse(a.getId(), a.getTrabajadorId(), t == null ? null : t.getNombres(),
                t == null ? null : t.getArea(), a.getPeriodoDesde(), a.getPeriodoDesde().plusYears(1).minusDays(1),
                a.getDias(), a.getReferencia(), a.getFechaPago(), a.getSueldoBase(), a.getCompensacion(), a.isAnulado(),
                a.getRegistradoPor(), a.getRegistradoEn());
    }
}
