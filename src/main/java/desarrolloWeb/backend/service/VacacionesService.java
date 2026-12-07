package desarrolloWeb.backend.service;

import desarrolloWeb.backend.entity.Ausencia;
import desarrolloWeb.backend.entity.Marcacion;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.repository.AcuerdoVacacionalRepository;
import desarrolloWeb.backend.repository.AusenciaRepository;
import desarrolloWeb.backend.repository.MarcacionRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/* Vacaciones según el D. Leg. 713 y su reglamento (D.S. 012-92-TR), con el fraccionamiento del D. Leg. 1405:
   - 30 días calendario de descanso pagado por cada año completo de servicios (contado desde la fecha de ingreso).
   - Récord vacacional: en el año debe haber al menos 260 días efectivos (jornada de 6 días por semana) o 210 (5 días).
     Las vacaciones, los descansos médicos y los permisos con goce cuentan como días efectivos.
   - Se gozan dentro del año siguiente a aquel en que se ganaron. Si no, la empresa paga además una indemnización
     equivalente a una remuneración ("triple vacacional").
   - Fraccionamiento: hasta 15 días pueden tomarse en partes de menos de 7 días (mínimo 1); el resto, en bloques de
     7 días seguidos o más.
   - Rol vacacional: el plan acordado entre trabajador y empresa. Aquí son las vacaciones programadas (aprobadas a
     futuro) y las solicitadas. */
@Service
public class VacacionesService {

    public static final int DIAS_POR_PERIODO = 30;
    public static final int MAXIMO_FRACCIONADO = 15;
    public static final int BLOQUE_MINIMO = 7;
    /* Aviso a RRHH cuando faltan estos días para que venza el plazo de goce */
    public static final int AVISO_DIAS = 60;

    public enum EstadoPeriodo {
        EN_CURSO,      // todavía no cumple el año: está acumulando
        SIN_RECORD,    // cumplió el año pero no llegó al récord vacacional: no genera derecho
        DISPONIBLE,    // ganó el derecho y tiene días por gozar
        POR_VENCER,    // le quedan menos de 60 días para gozarlos
        VENCIDO,       // se pasó el plazo sin gozarlos: corresponde indemnización
        PROGRAMADO,    // todos los días ya están gozados, aprobados o solicitados
        GOZADO         // los 30 días ya se gozaron
    }

    public record Periodo(int numero, LocalDate desde, LocalDate hasta, LocalDate derechoDesde, LocalDate venceEl,
                          int gozados, int programados, int solicitados, int saldo, int fraccionados,
                          int diasEfectivos, int recordRequerido, boolean recordCumplido, EstadoPeriodo estado,
                          long diasParaVencer, int reducidos) {
    }

    public record Resumen(Long trabajadorId, String nombres, String area, LocalDate fechaIngreso, int diasPorSemana,
                          int disponibles, int solicitados, List<Periodo> periodos, String alerta, String nivel) {
    }

    private final TrabajadorRepository trabajadorRepository;
    private final AusenciaRepository ausenciaRepository;
    private final MarcacionRepository marcacionRepository;
    private final AcuerdoVacacionalRepository acuerdoRepository;

    public VacacionesService(TrabajadorRepository trabajadorRepository, AusenciaRepository ausenciaRepository,
                             MarcacionRepository marcacionRepository, AcuerdoVacacionalRepository acuerdoRepository) {
        this.acuerdoRepository = acuerdoRepository;
        this.trabajadorRepository = trabajadorRepository;
        this.ausenciaRepository = ausenciaRepository;
        this.marcacionRepository = marcacionRepository;
    }

    /* Rol vacacional de todos los trabajadores activos, los que requieren atención primero */
    @Transactional(readOnly = true)
    public List<Resumen> rolVacacional() {
        return trabajadorRepository.findAll().stream()
                .filter(Trabajador::estaActivo)
                .filter(t -> t.getFechaIngreso() != null)
                .map(this::resumen)
                .sorted(Comparator.comparing((Resumen r) -> prioridad(r.nivel())).thenComparing(Resumen::nombres))
                .toList();
    }

    @Transactional(readOnly = true)
    public Resumen resumen(Trabajador t) {
        LocalDate hoy = hoy();
        if (t.getFechaIngreso() == null) {
            return new Resumen(t.getId(), t.getNombres(), t.getArea(), null, dias(t), 0, 0, List.of(),
                    "Sin fecha de ingreso: no se pueden calcular sus vacaciones", "info");
        }
        List<Ausencia> ausencias = ausenciaRepository.findByTrabajadorIdOrderByDesdeDesc(t.getId());
        List<Periodo> periodos = periodos(t, ausencias, hoy);
        int disponibles = periodos.stream().filter(p -> derecho(p.estado())).mapToInt(Periodo::saldo).sum();
        int solicitados = periodos.stream().mapToInt(Periodo::solicitados).sum();

        String alerta = null;
        String nivel = "ok";
        Periodo vencido = periodos.stream().filter(p -> p.estado() == EstadoPeriodo.VENCIDO).findFirst().orElse(null);
        Periodo porVencer = periodos.stream().filter(p -> p.estado() == EstadoPeriodo.POR_VENCER).findFirst().orElse(null);
        Periodo disponible = periodos.stream().filter(p -> p.estado() == EstadoPeriodo.DISPONIBLE).findFirst().orElse(null);
        if (vencido != null) {
            alerta = "Venció el plazo (" + vencido.venceEl() + ") con " + (diasPorPeriodo(t) - vencido.reducidos() - vencido.gozados())
                    + " días sin gozar: corresponde indemnización vacacional";
            nivel = "peligro";
        } else if (porVencer != null) {
            alerta = "Tiene " + porVencer.saldo() + " días por gozar y el plazo vence en " + porVencer.diasParaVencer()
                    + " días (" + porVencer.venceEl() + ")";
            nivel = "peligro";
        } else if (disponible != null && disponible.programados() + disponible.solicitados() == 0) {
            alerta = "Ya ganó " + disponible.saldo() + " días de vacaciones y no tiene nada programado (vence el "
                    + disponible.venceEl() + ")";
            nivel = "alerta";
        } else if (disponible != null) {
            alerta = "Tiene " + disponible.saldo() + " días disponibles";
            nivel = "info";
        }
        return new Resumen(t.getId(), t.getNombres(), t.getArea(), t.getFechaIngreso(), dias(t), disponibles, solicitados,
                periodos, alerta, nivel);
    }

    /* Valida una nueva solicitud de vacaciones según el saldo y el fraccionamiento.
       adelanto = RRHH puede adelantar días del periodo en curso (acuerdo por escrito, art. 13 D. Leg. 713). */
    @Transactional(readOnly = true)
    public void validarSolicitud(Trabajador t, LocalDate desde, LocalDate hasta, boolean adelanto) {
        if (t.getFechaIngreso() == null) {
            throw new desarrolloWeb.backend.exception.ReglaNegocioException(
                    "La ficha no tiene fecha de ingreso: RRHH debe completarla para calcular las vacaciones");
        }
        int pedidos = (int) ChronoUnit.DAYS.between(desde, hasta) + 1;
        Resumen r = resumen(t);
        int limite = r.disponibles();
        Periodo enCurso = r.periodos().stream().filter(p -> p.estado() == EstadoPeriodo.EN_CURSO).findFirst().orElse(null);
        if (adelanto && enCurso != null) {
            limite += enCurso.saldo();
        }
        if (pedidos > limite) {
            String detalle = r.disponibles() == 0 && enCurso != null
                    ? " Su primer derecho se gana el " + enCurso.derechoDesde() + " (un año desde su ingreso)."
                    : "";
            throw new desarrolloWeb.backend.exception.ReglaNegocioException("Pide " + pedidos + " días de vacaciones y tiene "
                    + limite + " disponibles." + detalle + (adelanto ? "" : " Un adelanto lo acuerda y registra RRHH."));
        }
        // Fraccionamiento: los bloques de menos de 7 días no pueden sumar más de 15 en el periodo
        if (pedidos < BLOQUE_MINIMO) {
            Periodo destino = r.periodos().stream().filter(p -> p.saldo() > 0
                    && (derecho(p.estado()) || (adelanto && p.estado() == EstadoPeriodo.EN_CURSO))).findFirst().orElse(null);
            if (destino != null && destino.fraccionados() + destino.reducidos() + pedidos > MAXIMO_FRACCIONADO) {
                throw new desarrolloWeb.backend.exception.ReglaNegocioException("En el periodo " + destino.numero() + " ya se usaron "
                        + (destino.fraccionados() + destino.reducidos()) + " días en partes de menos de 7 días o reducidos por acuerdo; la ley permite hasta "
                        + MAXIMO_FRACCIONADO + ". Pide un bloque de " + BLOQUE_MINIMO + " días seguidos o más.");
            }
        }
    }

    // ---------- Cálculo ----------

    List<Periodo> periodos(Trabajador t, List<Ausencia> ausencias, LocalDate hoy) {
        LocalDate ingreso = t.getFechaIngreso();
        List<LocalDate[]> rangos = new ArrayList<>();
        for (int n = 0; !ingreso.plusYears(n).isAfter(hoy); n++) {
            rangos.add(new LocalDate[]{ingreso.plusYears(n), ingreso.plusYears(n + 1L).minusDays(1)});
        }
        int cantidad = rangos.size();
        int[] gozados = new int[cantidad];
        int[] programados = new int[cantidad];
        int[] solicitados = new int[cantidad];
        int[] fraccionados = new int[cantidad];
        // Días vendidos por acuerdo de reducción (D. Leg. 1405): ese periodo tiene menos días por gozar
        int[] reducidos = new int[cantidad];
        int[] capacidad = new int[cantidad];
        List<desarrolloWeb.backend.entity.AcuerdoVacacional> acuerdos = t.getId() == null ? List.of()
                : acuerdoRepository.findByTrabajadorIdAndAnuladoFalse(t.getId());
        for (int i = 0; i < cantidad; i++) {
            LocalDate inicio = rangos.get(i)[0];
            reducidos[i] = acuerdos.stream().filter(a -> a.getPeriodoDesde().equals(inicio))
                    .mapToInt(desarrolloWeb.backend.entity.AcuerdoVacacional::getDias).sum();
            capacidad[i] = Math.max(0, diasPorPeriodo(t) - reducidos[i]);
        }

        // Cada día de vacaciones (aprobadas o solicitadas) se imputa al periodo más antiguo que tenga días libres
        List<Ausencia> vacaciones = ausencias.stream()
                .filter(a -> a.getTipo() == Ausencia.Tipo.VACACIONES)
                .filter(a -> a.getEstado() == Ausencia.Estado.APROBADA || a.getEstado() == Ausencia.Estado.PENDIENTE)
                .sorted(Comparator.comparing(Ausencia::getDesde))
                .toList();
        for (Ausencia a : vacaciones) {
            boolean corta = a.dias() < BLOQUE_MINIMO;
            for (LocalDate d = a.getDesde(); !d.isAfter(a.getHasta()); d = d.plusDays(1)) {
                int i = 0;
                while (i < cantidad && gozados[i] + programados[i] + solicitados[i] >= capacidad[i]) i++;
                if (i == cantidad) break;
                if (a.getEstado() == Ausencia.Estado.PENDIENTE) solicitados[i]++;
                else if (d.isBefore(hoy)) gozados[i]++;
                else programados[i]++;
                if (corta) fraccionados[i]++;
            }
        }

        Set<LocalDate> justificados = new HashSet<>();
        ausencias.stream().filter(a -> a.getEstado() == Ausencia.Estado.APROBADA)
                .filter(a -> a.getTipo().conGoce() && a.getTipo().ausente())
                .forEach(a -> { for (LocalDate d = a.getDesde(); !d.isAfter(a.getHasta()); d = d.plusDays(1)) justificados.add(d); });
        LocalDate primeraMarcacion = marcacionRepository.findByTrabajadorId(t.getId()).stream()
                .map(m -> m.getFechaHora().toLocalDate()).min(LocalDate::compareTo).orElse(null);

        int requerido = dias(t) == 6 ? 260 : 210;
        List<Periodo> lista = new ArrayList<>();
        for (int i = 0; i < cantidad; i++) {
            LocalDate desde = rangos.get(i)[0];
            LocalDate hasta = rangos.get(i)[1];
            LocalDate derechoDesde = hasta.plusDays(1);
            LocalDate venceEl = derechoDesde.plusYears(1).minusDays(1);
            int efectivos = efectivos(t, desde, hasta, hoy, primeraMarcacion, justificados);
            boolean completo = !derechoDesde.isAfter(hoy);
            boolean record = efectivos >= requerido;
            int saldo = capacidad[i] - gozados[i] - programados[i] - solicitados[i];
            long paraVencer = ChronoUnit.DAYS.between(hoy, venceEl);
            EstadoPeriodo estado;
            if (!completo) estado = EstadoPeriodo.EN_CURSO;
            else if (!record) estado = EstadoPeriodo.SIN_RECORD;
            else if (gozados[i] >= capacidad[i]) estado = EstadoPeriodo.GOZADO;
            else if (venceEl.isBefore(hoy)) estado = EstadoPeriodo.VENCIDO;
            else if (saldo <= 0) estado = EstadoPeriodo.PROGRAMADO;
            else if (paraVencer <= AVISO_DIAS) estado = EstadoPeriodo.POR_VENCER;
            else estado = EstadoPeriodo.DISPONIBLE;
            lista.add(new Periodo(i + 1, desde, hasta, derechoDesde, venceEl, gozados[i], programados[i], solicitados[i],
                    Math.max(0, estado == EstadoPeriodo.SIN_RECORD ? 0 : saldo), fraccionados[i], efectivos, requerido,
                    record, estado, paraVencer, reducidos[i]));
        }
        return lista;
    }

    public static int diasPorPeriodo(Trabajador trabajador) {
        return trabajador != null && ("MICROEMPRESA".equals(trabajador.getRegimenLaboral())
                || "PEQUENA_EMPRESA".equals(trabajador.getRegimenLaboral())) ? 15 : DIAS_POR_PERIODO;
    }

    /* Días efectivos del periodo (proyectados al año completo si está en curso). Las faltas solo se cuentan desde que
       el trabajador usa el sistema de asistencia (antes no hay registro). Vacaciones, descansos médicos y permisos con
       goce cuentan como días trabajados. */
    private int efectivos(Trabajador t, LocalDate desde, LocalDate hasta, LocalDate hoy, LocalDate primeraMarcacion,
                          Set<LocalDate> justificados) {
        int laborables = 0;
        int faltas = 0;
        Set<LocalDate> conMarcacion = new HashSet<>();
        LocalDate finRevision = hasta.isBefore(hoy) ? hasta : hoy.minusDays(1);
        if (primeraMarcacion != null && !finRevision.isBefore(desde)) {
            for (Marcacion m : marcacionRepository.findByTrabajadorIdAndFechaHoraBetweenOrderByFechaHoraAsc(
                    t.getId(), desde.atStartOfDay(), finRevision.atTime(LocalTime.MAX))) {
                if (!"RECHAZADA".equals(m.getVerificacion())) conMarcacion.add(m.getFechaHora().toLocalDate());
            }
        }
        for (LocalDate d = desde; !d.isAfter(hasta); d = d.plusDays(1)) {
            if (!laborable(d, dias(t))) continue;
            laborables++;
            boolean revisable = primeraMarcacion != null && !d.isBefore(primeraMarcacion) && !d.isAfter(finRevision);
            if (revisable && !conMarcacion.contains(d) && !justificados.contains(d)) faltas++;
        }
        return laborables - faltas;
    }

    private static boolean laborable(LocalDate d, int diasPorSemana) {
        return d.getDayOfWeek() != DayOfWeek.SUNDAY && (diasPorSemana == 6 || d.getDayOfWeek() != DayOfWeek.SATURDAY);
    }

    private static boolean derecho(EstadoPeriodo e) {
        return e == EstadoPeriodo.DISPONIBLE || e == EstadoPeriodo.POR_VENCER || e == EstadoPeriodo.VENCIDO
                || e == EstadoPeriodo.PROGRAMADO;
    }

    private static int dias(Trabajador t) {
        return t.getDiasPorSemana() == null ? 5 : t.getDiasPorSemana();
    }

    private static int prioridad(String nivel) {
        return switch (nivel) {
            case "peligro" -> 0;
            case "alerta" -> 1;
            case "info" -> 2;
            default -> 3;
        };
    }

    private static LocalDate hoy() {
        return LocalDate.now(PortalService.ZONA);
    }
}
