package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.NominaDtos.SobretiempoRequest;
import desarrolloWeb.backend.dto.NominaDtos.SobretiempoResponse;
import desarrolloWeb.backend.entity.EstadoPlanilla;
import desarrolloWeb.backend.entity.Sobretiempo;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.MarcacionRepository;
import desarrolloWeb.backend.repository.PlanillaRepository;
import desarrolloWeb.backend.repository.SobretiempoRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.util.CalculadoraPlanilla;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/* Sobretiempo (D.S. 007-2002-TR): es voluntario; RRHH registra las horas extra de los días que el trabajador asistió.
   Se pagan en la planilla del mes: valor hora = sueldo / 30 / 8, con 25 % adicional las 2 primeras horas
   del día y 35 % las siguientes. */
@Service
public class SobretiempoService {

    private final SobretiempoRepository sobretiempoRepository;
    private final TrabajadorRepository trabajadorRepository;
    private final MarcacionRepository marcacionRepository;
    private final PlanillaRepository planillaRepository;

    public SobretiempoService(SobretiempoRepository sobretiempoRepository, TrabajadorRepository trabajadorRepository,
                              MarcacionRepository marcacionRepository, PlanillaRepository planillaRepository) {
        this.sobretiempoRepository = sobretiempoRepository;
        this.trabajadorRepository = trabajadorRepository;
        this.marcacionRepository = marcacionRepository;
        this.planillaRepository = planillaRepository;
    }

    @Transactional(readOnly = true)
    public List<SobretiempoResponse> listar(int anio, int mes) {
        YearMonth periodo = YearMonth.of(anio, mes);
        List<Sobretiempo> lista = sobretiempoRepository.findByFechaBetweenOrderByFechaDesc(periodo.atDay(1), periodo.atEndOfMonth());
        Map<Long, Trabajador> trabajadores = trabajadorRepository.findAllById(
                lista.stream().map(Sobretiempo::getTrabajadorId).distinct().toList()).stream()
                .collect(Collectors.toMap(Trabajador::getId, Function.identity()));
        return lista.stream().map(s -> toResponse(s, trabajadores.get(s.getTrabajadorId()))).toList();
    }

    @Transactional
    public SobretiempoResponse registrar(SobretiempoRequest datos, String usuario) {
        Trabajador t = trabajadorRepository.findById(datos.trabajadorId())
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el trabajador " + datos.trabajadorId()));
        if (t.getSueldo() == null) {
            throw new ReglaNegocioException(t.getNombres() + " no tiene sueldo registrado");
        }
        LocalDate fecha = datos.fecha();
        if (fecha.isAfter(LocalDate.now(PortalService.ZONA))) {
            throw new ReglaNegocioException("Solo se registra el sobretiempo ya trabajado");
        }
        if (t.getFechaIngreso() != null && fecha.isBefore(t.getFechaIngreso())) {
            throw new ReglaNegocioException("Ese día " + t.getNombres() + " todavía no trabajaba en la empresa");
        }
        validarMesAbierto(fecha);
        boolean asistio = marcacionRepository.findByTrabajadorIdAndFechaHoraBetweenOrderByFechaHoraAsc(
                t.getId(), fecha.atStartOfDay(), fecha.atTime(LocalTime.MAX)).stream()
                .anyMatch(m -> !"RECHAZADA".equals(m.getVerificacion()));
        if (!asistio) {
            throw new ReglaNegocioException(t.getNombres() + " no marcó asistencia el " + fecha
                    + ": el sobretiempo solo se registra en días trabajados");
        }
        if (sobretiempoRepository.existsByTrabajadorIdAndFecha(t.getId(), fecha)) {
            throw new ReglaNegocioException("Ya hay sobretiempo registrado para " + t.getNombres() + " el " + fecha
                    + "; elimínalo y regístralo de nuevo si hay que corregirlo");
        }
        Sobretiempo s = new Sobretiempo();
        s.setTrabajadorId(t.getId());
        s.setFecha(fecha);
        s.setHoras(datos.horas());
        s.setMotivo(datos.motivo() == null || datos.motivo().isBlank() ? null : datos.motivo().trim());
        s.setRegistradoPor(usuario);
        s.setRegistradoEn(LocalDateTime.now());
        return toResponse(sobretiempoRepository.save(s), t);
    }

    @Transactional
    public void eliminar(Long id) {
        Sobretiempo s = sobretiempoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el registro de sobretiempo " + id));
        validarMesAbierto(s.getFecha());
        sobretiempoRepository.delete(s);
    }

    /* Horas extra de cada día del mes (para la planilla) */
    @Transactional(readOnly = true)
    public List<BigDecimal> horasDelMes(Long trabajadorId, YearMonth periodo) {
        return sobretiempoRepository.findByTrabajadorIdAndFechaBetween(trabajadorId, periodo.atDay(1), periodo.atEndOfMonth())
                .stream().map(Sobretiempo::getHoras).toList();
    }

    private void validarMesAbierto(LocalDate fecha) {
        planillaRepository.findByAnioAndMes(fecha.getYear(), fecha.getMonthValue())
                .filter(p -> p.getEstado() == EstadoPlanilla.APROBADA)
                .ifPresent(p -> {
                    throw new ReglaNegocioException("La planilla de " + PlanillaService.nombrePeriodo(YearMonth.from(fecha))
                            + " ya fue aprobada: no se puede cambiar su sobretiempo");
                });
    }

    private static SobretiempoResponse toResponse(Sobretiempo s, Trabajador t) {
        BigDecimal dos = BigDecimal.valueOf(2);
        BigDecimal importe = t == null || t.getSueldo() == null ? BigDecimal.ZERO
                : CalculadoraPlanilla.sobretiempo(t.getSueldo(), List.of(s.getHoras())).total();
        return new SobretiempoResponse(s.getId(), s.getTrabajadorId(), t == null ? null : t.getNombres(),
                t == null ? null : t.getArea(), s.getFecha(), s.getHoras(), s.getHoras().min(dos),
                s.getHoras().subtract(dos).max(BigDecimal.ZERO), importe, s.getMotivo(), s.getRegistradoPor(),
                s.getRegistradoEn());
    }
}
