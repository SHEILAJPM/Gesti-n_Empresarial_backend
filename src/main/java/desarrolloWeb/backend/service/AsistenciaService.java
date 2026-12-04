
package desarrolloWeb.backend.service;

import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.entity.Marcacion;
import desarrolloWeb.backend.entity.TipoMarcacion;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.dto.IntentoMarcacionResponse;
import desarrolloWeb.backend.dto.TrabajadorResponse;
import desarrolloWeb.backend.entity.FotoAsistencia;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.repository.FotoAsistenciaRepository;
import desarrolloWeb.backend.repository.IntentoMarcacionRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.dto.ResumenAsistenciaResponse;
import desarrolloWeb.backend.entity.Sede;
import desarrolloWeb.backend.entity.Ausencia;
import desarrolloWeb.backend.util.CalculadoraAsistencia;
import desarrolloWeb.backend.util.CalculadoraPlanilla;
import desarrolloWeb.backend.repository.MarcacionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.NoSuchElementException;

@Service
public class AsistenciaService {

    private final PersonalService personalService;
    private final MarcacionRepository marcacionRepository;

    private final IntentoMarcacionRepository intentoRepository;
    private final FotoAsistenciaRepository fotoRepository;
    private final TrabajadorRepository trabajadorRepository;
    private final SedeService sedeService;
    private final AusenciaService ausenciaService;
    private final Clock reloj = Clock.system(PortalService.ZONA);

    public AsistenciaService(
            PersonalService personalService,
            MarcacionRepository marcacionRepository,
            IntentoMarcacionRepository intentoRepository,
            FotoAsistenciaRepository fotoRepository,
            TrabajadorRepository trabajadorRepository,
            SedeService sedeService,
            AusenciaService ausenciaService) {
        this.ausenciaService = ausenciaService;
        this.trabajadorRepository = trabajadorRepository;
        this.sedeService = sedeService;
        this.personalService = personalService;
        this.marcacionRepository = marcacionRepository;
        this.intentoRepository = intentoRepository;
        this.fotoRepository = fotoRepository;
    }

    /* Marcaciones rechazadas en el portal (fuera del radio o GPS impreciso), las más recientes primero */
    @Transactional(readOnly = true)
    public List<IntentoMarcacionResponse> listarIntentos() {
        Map<Long, String> nombres = personalService.listar(null, null).stream()
                .collect(Collectors.toMap(TrabajadorResponse::id, TrabajadorResponse::nombres));
        return intentoRepository.findTop200ByOrderByFechaHoraDesc().stream()
                .map(i -> new IntentoMarcacionResponse(i.getId(), i.getTrabajadorId(),
                        nombres.getOrDefault(i.getTrabajadorId(), "Trabajador #" + i.getTrabajadorId()), i.getFechaHora(),
                        i.getTipo(), i.getDistanciaMetros(), i.getPrecisionMetros(), i.getLatitud(), i.getLongitud(),
                        i.getMotivo(), i.getFotoId()))
                .toList();
    }

    @Transactional
    public Marcacion marcar(
            String documentoIdentidad,
            TipoMarcacion tipo,
            LocalDateTime fechaHora) {

        Trabajador trabajador =
                personalService.buscarPorDocumento(documentoIdentidad)
                        .orElseThrow(() -> new NoSuchElementException(
                                "No existe un trabajador con documento "
                                        + documentoIdentidad));

        if (!trabajador.estaActivo()) {
            throw new ReglaNegocioException(trabajador.getNombres()
                    + " está cesado y no puede registrar asistencia");
        }

        Marcacion marcacion = new Marcacion();
        marcacion.setTrabajadorId(trabajador.getId());
        marcacion.setTipo(tipo);
        // La hora la pone el servidor: el registro manual de RRHH tampoco acepta horas enviadas por el cliente
        marcacion.setFechaHora(LocalDateTime.now(PortalService.ZONA));
        marcacion.setOrigen("RRHH");

        return marcacionRepository.save(marcacion);
    }

    /* Foto de una marcación o de un intento rechazado, para que RRHH la revise */
    @Transactional(readOnly = true)
    public FotoAsistencia foto(Long fotoId) {
        return fotoRepository.findById(fotoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la foto " + fotoId));
    }

    /* Resumen del mes por trabajador: días, horas, tardanzas y faltas según su horario (o el de la sede).
       Los días con vacaciones, descanso médico o permiso aprobados no son faltas. */
    @Transactional(readOnly = true)
    public ResumenAsistenciaResponse resumenMensual(int anio, int mes) {
        YearMonth periodo = validarPeriodo(anio, mes);
        Sede sede = sedeService.activa().orElse(null);
        LocalTime horaEntrada = sede != null ? sede.getHoraEntrada() : LocalTime.of(8, 0);
        int tolerancia = sede != null ? sede.getToleranciaMinutos() : 10;

        Map<Long, List<Marcacion>> porTrabajador = marcacionRepository
                .findByFechaHoraBetween(periodo.atDay(1).atStartOfDay(), periodo.atEndOfMonth().atTime(LocalTime.MAX))
                .stream().collect(Collectors.groupingBy(Marcacion::getTrabajadorId));
        Map<Long, List<Ausencia>> ausencias = ausenciaService.aprobadasDelMes(periodo);

        List<ResumenAsistenciaResponse.Fila> filas = trabajadorRepository.findAll().stream()
                .filter(t -> porTrabajador.containsKey(t.getId())
                        || CalculadoraPlanilla.diasLaborados(t.getFechaIngreso(), t.getFechaCese(), periodo) > 0
                        || (t.getFechaIngreso() == null && t.estaActivo()))
                .map(t -> fila(t, calcular(t, periodo, porTrabajador.getOrDefault(t.getId(), List.of()),
                        ausencias.getOrDefault(t.getId(), List.of()), horaEntrada, tolerancia)))
                .sorted(Comparator.comparing(ResumenAsistenciaResponse.Fila::nombres))
                .toList();
        return new ResumenAsistenciaResponse(anio, mes, horaEntrada, tolerancia, filas);
    }

    /* Resumen del mes de un solo trabajador (su propio "Mi espacio") */
    @Transactional(readOnly = true)
    public ResumenAsistenciaResponse.Fila resumenDe(Trabajador t, int anio, int mes) {
        YearMonth periodo = validarPeriodo(anio, mes);
        return fila(t, asistenciaDe(t, periodo));
    }

    /* Asistencia de un trabajador en el mes, con sus ausencias aprobadas (la usa también la planilla) */
    @Transactional(readOnly = true)
    public CalculadoraAsistencia.Resultado asistenciaDe(Trabajador t, YearMonth periodo) {
        Sede sede = sedeService.activa().orElse(null);
        LocalTime horaEntrada = sede != null ? sede.getHoraEntrada() : LocalTime.of(8, 0);
        int tolerancia = sede != null ? sede.getToleranciaMinutos() : 10;
        List<Marcacion> marcaciones = marcacionRepository.findByTrabajadorIdAndFechaHoraBetweenOrderByFechaHoraAsc(
                t.getId(), periodo.atDay(1).atStartOfDay(), periodo.atEndOfMonth().atTime(LocalTime.MAX));
        List<Ausencia> ausencias = ausenciaService.aprobadasDelMes(periodo).getOrDefault(t.getId(), List.of());
        return calcular(t, periodo, marcaciones, ausencias, horaEntrada, tolerancia);
    }

    private CalculadoraAsistencia.Resultado calcular(Trabajador t, YearMonth periodo, List<Marcacion> marcaciones,
                                                     List<Ausencia> ausencias, LocalTime entradaSede, int tolerancia) {
        // Horario propio del trabajador (turno); si no tiene, el de su sede; si no, el de la principal
        LocalTime entrada = t.getHoraEntrada() != null ? t.getHoraEntrada()
                : t.getSedeId() != null ? sedeService.porId(t.getSedeId()).map(Sede::getHoraEntrada).orElse(entradaSede)
                : entradaSede;
        // Las marcaciones pendientes de verificación o rechazadas no cuentan
        marcaciones = marcaciones.stream().filter(Marcacion::cuenta).toList();
        return CalculadoraAsistencia.calcular(marcaciones, periodo, t.getFechaIngreso(), t.getFechaCese(),
                LocalDate.now(reloj), entrada, tolerancia, AusenciaService.diasJustificados(ausencias, periodo),
                AusenciaService.diasLactancia(ausencias, periodo));
    }

    private static ResumenAsistenciaResponse.Fila fila(Trabajador t, CalculadoraAsistencia.Resultado r) {
        return new ResumenAsistenciaResponse.Fila(t.getId(), t.getNombres(), t.getDocumentoIdentidad(),
                t.getArea(), r.diasLaborables(), r.diasAsistidos(), r.faltas(), r.tardanzas(),
                r.minutosTardanza(), r.horasTrabajadas(), r.diasSinSalida(), r.diasJustificados());
    }

    private YearMonth validarPeriodo(int anio, int mes) {
        if (mes < 1 || mes > 12) {
            throw new IllegalArgumentException("El mes debe estar entre 1 y 12");
        }
        YearMonth periodo = YearMonth.of(anio, mes);
        if (periodo.isAfter(YearMonth.from(LocalDate.now(reloj)))) {
            throw new IllegalArgumentException("No hay asistencia de un mes futuro");
        }
        return periodo;
    }

    /* Posible abandono de trabajo (D.S. 003-97-TR, art. 25 h): faltas injustificadas por más de 3 días seguidos,
       más de 5 en 30 días o más de 15 en 180 días. Solo cuenta desde que el trabajador usa el sistema de asistencia
       (antes no hay registro). Las ausencias aprobadas no son faltas. RRHH decide: el sistema solo avisa. */
    public record AlertaAbandono(Long trabajadorId, String nombres, String area, String causal, int faltasSeguidas,
                                 int faltasEn30Dias, int faltasEn180Dias, List<LocalDate> ultimasFaltas) {
    }

    @Transactional(readOnly = true)
    public List<AlertaAbandono> posiblesAbandonos() {
        LocalDate hoy = LocalDate.now(reloj);
        LocalDate desde = hoy.minusDays(180);
        List<AlertaAbandono> alertas = new java.util.ArrayList<>();
        for (Trabajador t : trabajadorRepository.findAll()) {
            if (!t.estaActivo()) continue;
            List<Marcacion> marcaciones = marcacionRepository.findByTrabajadorIdAndFechaHoraBetweenOrderByFechaHoraAsc(
                    t.getId(), desde.atStartOfDay(), hoy.atStartOfDay());
            List<Marcacion> todas = marcacionRepository.findByTrabajadorId(t.getId());
            if (todas.isEmpty()) continue;
            LocalDate primera = todas.stream().map(m -> m.getFechaHora().toLocalDate()).min(LocalDate::compareTo).orElseThrow();
            java.util.Set<LocalDate> presentes = marcaciones.stream().filter(m -> !"RECHAZADA".equals(m.getVerificacion()))
                    .map(m -> m.getFechaHora().toLocalDate()).collect(Collectors.toSet());
            java.util.Set<LocalDate> justificados = new java.util.HashSet<>();
            for (Ausencia a : ausenciaService.aprobadasEntre(t.getId(), desde, hoy)) {
                if (!a.getTipo().ausente()) continue;
                for (LocalDate d = a.getDesde(); !d.isAfter(a.getHasta()); d = d.plusDays(1)) justificados.add(d);
            }
            int diasSemana = t.getDiasPorSemana() == null ? 5 : t.getDiasPorSemana();
            LocalDate inicio = primera.isAfter(desde) ? primera : desde;
            if (t.getFechaIngreso() != null && t.getFechaIngreso().isAfter(inicio)) inicio = t.getFechaIngreso();
            List<LocalDate> faltas = new java.util.ArrayList<>();
            int seguidas = 0;
            int maxSeguidas = 0;
            for (LocalDate d = inicio; d.isBefore(hoy); d = d.plusDays(1)) {
                boolean laborable = d.getDayOfWeek() != java.time.DayOfWeek.SUNDAY
                        && (diasSemana == 6 || d.getDayOfWeek() != java.time.DayOfWeek.SATURDAY);
                if (!laborable) continue;
                if (!presentes.contains(d) && !justificados.contains(d)) {
                    faltas.add(d);
                    maxSeguidas = Math.max(maxSeguidas, ++seguidas);
                } else {
                    seguidas = 0;
                }
            }
            int max30 = 0;
            for (LocalDate f : faltas) {
                LocalDate fin = f.plusDays(29);
                max30 = Math.max(max30, (int) faltas.stream().filter(x -> !x.isBefore(f) && !x.isAfter(fin)).count());
            }
            String causal = maxSeguidas > 3 ? "Más de 3 días seguidos de falta injustificada (" + maxSeguidas + ")"
                    : max30 > 5 ? "Más de 5 faltas injustificadas en 30 días (" + max30 + ")"
                    : faltas.size() > 15 ? "Más de 15 faltas injustificadas en 180 días (" + faltas.size() + ")"
                    : null;
            if (causal != null) {
                alertas.add(new AlertaAbandono(t.getId(), t.getNombres(), t.getArea(), causal, maxSeguidas, max30, faltas.size(),
                        faltas.subList(Math.max(0, faltas.size() - 10), faltas.size())));
            }
        }
        return alertas;
    }

    public List<Marcacion> listarTodas() {
        return marcacionRepository.findAll();
    }

    public List<Marcacion> listarPorTrabajador(Long trabajadorId) {
        return marcacionRepository.findByTrabajadorId(trabajadorId);
    }
    
public List<Marcacion> listarPorTrabajadorJPQL(Long trabajadorId) {
    return marcacionRepository.buscarPorTrabajadorJPQL(trabajadorId);
}

}
