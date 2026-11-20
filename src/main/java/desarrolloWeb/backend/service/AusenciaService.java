package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.AusenciaDtos.AusenciaRequest;
import desarrolloWeb.backend.dto.AusenciaDtos.AusenciaResponse;
import desarrolloWeb.backend.dto.AusenciaDtos.ResolverRequest;
import desarrolloWeb.backend.dto.AusenciaDtos.SaldoVacaciones;
import desarrolloWeb.backend.entity.Ausencia;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.AusenciaRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/* Vacaciones, descansos médicos y permisos.
   El trabajador los pide desde "Mi espacio" (quedan PENDIENTE) y RRHH los aprueba o rechaza.
   RRHH también los registra ya aprobados, por ejemplo para justificar una falta. */
@Service
public class AusenciaService {

    /* Una sola solicitud no puede pasar de este tope (vacaciones completas + margen) */
    static final int MAX_DIAS = 90;
    static final int DIAS_VACACIONES_ANUALES = 30;
    private static final List<Ausencia.Estado> VIGENTES = List.of(Ausencia.Estado.PENDIENTE, Ausencia.Estado.APROBADA);
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AusenciaRepository ausenciaRepository;
    private final TrabajadorRepository trabajadorRepository;
    private final FichaService fichaService;
    private final Clock reloj = Clock.system(PortalService.ZONA);

    public AusenciaService(AusenciaRepository ausenciaRepository, TrabajadorRepository trabajadorRepository,
                           FichaService fichaService) {
        this.ausenciaRepository = ausenciaRepository;
        this.trabajadorRepository = trabajadorRepository;
        this.fichaService = fichaService;
    }

    @Transactional(readOnly = true)
    public List<AusenciaResponse> listar() {
        return mapear(ausenciaRepository.findAllByOrderBySolicitadaEnDesc());
    }

    /* RRHH registra la ausencia ya aprobada */
    @Transactional
    public AusenciaResponse registrar(AusenciaRequest datos, String usuario) {
        if (datos.trabajadorId() == null) {
            throw new IllegalArgumentException("Elige al trabajador");
        }
        Trabajador t = trabajadorRepository.findById(datos.trabajadorId())
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el trabajador " + datos.trabajadorId()));
        Ausencia a = nueva(t, datos, usuario);
        a.setEstado(Ausencia.Estado.APROBADA);
        a.setResueltaPor(usuario);
        a.setResueltaEn(a.getSolicitadaEn());
        return mapear(List.of(ausenciaRepository.save(a))).getFirst();
    }

    @Transactional
    public AusenciaResponse resolver(Long id, ResolverRequest datos, String usuario) {
        Ausencia a = obtener(id);
        if (a.getEstado() != Ausencia.Estado.PENDIENTE) {
            throw new ReglaNegocioException("La solicitud ya fue " + a.getEstado().name().toLowerCase());
        }
        boolean aprobar = Boolean.TRUE.equals(datos.aprobar());
        if (!aprobar && (datos.comentario() == null || datos.comentario().isBlank())) {
            throw new IllegalArgumentException("Explica al trabajador por qué se rechaza");
        }
        a.setEstado(aprobar ? Ausencia.Estado.APROBADA : Ausencia.Estado.RECHAZADA);
        a.setResueltaPor(usuario);
        a.setResueltaEn(LocalDateTime.now(reloj));
        a.setComentario(limpio(datos.comentario()));
        return mapear(List.of(a)).getFirst();
    }

    /* RRHH deja sin efecto una ausencia (registrada por error o el trabajador al final sí vino) */
    @Transactional
    public AusenciaResponse anular(Long id, String usuario) {
        Ausencia a = obtener(id);
        if (a.getEstado() == Ausencia.Estado.RECHAZADA || a.getEstado() == Ausencia.Estado.ANULADA) {
            throw new ReglaNegocioException("La ausencia ya está " + a.getEstado().name().toLowerCase());
        }
        a.setEstado(Ausencia.Estado.ANULADA);
        a.setResueltaPor(usuario);
        a.setResueltaEn(LocalDateTime.now(reloj));
        return mapear(List.of(a)).getFirst();
    }

    // ---- Mi espacio ----

    @Transactional(readOnly = true)
    public List<AusenciaResponse> misAusencias(String username) {
        return mapear(ausenciaRepository.findByTrabajadorIdOrderByDesdeDesc(fichaService.de(username).getId()));
    }

    @Transactional
    public AusenciaResponse solicitar(String username, AusenciaRequest datos) {
        Trabajador yo = fichaService.de(username);
        if (datos.desde().isBefore(LocalDate.now(reloj).minusDays(30))) {
            throw new IllegalArgumentException("Solo puedes pedir días desde hace un mes; para fechas anteriores habla con RRHH");
        }
        return mapear(List.of(ausenciaRepository.save(nueva(yo, datos, username)))).getFirst();
    }

    /* El trabajador retira su solicitud mientras sigue pendiente */
    @Transactional
    public AusenciaResponse retirarMia(String username, Long id) {
        Trabajador yo = fichaService.de(username);
        Ausencia a = obtener(id);
        if (!a.getTrabajadorId().equals(yo.getId())) {
            throw new RecursoNoEncontradoException("No tienes una solicitud con id " + id);
        }
        if (a.getEstado() != Ausencia.Estado.PENDIENTE) {
            throw new ReglaNegocioException("Solo puedes retirar una solicitud pendiente; pídele a RRHH que la anule");
        }
        a.setEstado(Ausencia.Estado.ANULADA);
        a.setResueltaPor(username);
        a.setResueltaEn(LocalDateTime.now(reloj));
        return mapear(List.of(a)).getFirst();
    }

    @Transactional(readOnly = true)
    public SaldoVacaciones miSaldo(String username, int anio) {
        return saldo(fichaService.de(username).getId(), anio);
    }

    @Transactional(readOnly = true)
    public SaldoVacaciones saldo(Long trabajadorId, int anio) {
        LocalDate inicio = LocalDate.of(anio, 1, 1);
        LocalDate fin = LocalDate.of(anio, 12, 31);
        int usados = 0;
        int pendientes = 0;
        for (Ausencia a : ausenciaRepository.buscarCruces(trabajadorId, VIGENTES, inicio, fin)) {
            if (a.getTipo() != Ausencia.Tipo.VACACIONES) continue;
            LocalDate d = a.getDesde().isBefore(inicio) ? inicio : a.getDesde();
            LocalDate h = a.getHasta().isAfter(fin) ? fin : a.getHasta();
            int dias = (int) (h.toEpochDay() - d.toEpochDay()) + 1;
            if (a.getEstado() == Ausencia.Estado.APROBADA) usados += dias; else pendientes += dias;
        }
        return new SaldoVacaciones(anio, DIAS_VACACIONES_ANUALES, usados, pendientes,
                Math.max(0, DIAS_VACACIONES_ANUALES - usados - pendientes));
    }

    // ---- Para asistencia y planilla ----

    /* Ausencias aprobadas que tocan el mes, por trabajador */
    @Transactional(readOnly = true)
    public Map<Long, List<Ausencia>> aprobadasDelMes(YearMonth periodo) {
        return ausenciaRepository.buscarEnRango(List.of(Ausencia.Estado.APROBADA), periodo.atDay(1), periodo.atEndOfMonth())
                .stream().collect(Collectors.groupingBy(Ausencia::getTrabajadorId));
    }

    /* Días del mes cubiertos por alguna ausencia aprobada (no son faltas) */
    public static Set<LocalDate> diasJustificados(List<Ausencia> ausencias, YearMonth periodo) {
        Set<LocalDate> dias = new HashSet<>();
        for (Ausencia a : ausencias) {
            for (LocalDate d = a.getDesde(); !d.isAfter(a.getHasta()); d = d.plusDays(1)) {
                if (YearMonth.from(d).equals(periodo)) dias.add(d);
            }
        }
        return dias;
    }

    /* Días laborables (lunes a viernes) del mes con permiso sin goce, dentro de [desde, hasta] */
    public static int diasSinGoce(List<Ausencia> ausencias, YearMonth periodo, LocalDate desde, LocalDate hasta) {
        Set<LocalDate> dias = new HashSet<>();
        for (Ausencia a : ausencias) {
            if (a.getTipo().conGoce()) continue;
            for (LocalDate d = a.getDesde(); !d.isAfter(a.getHasta()); d = d.plusDays(1)) {
                boolean laborable = d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY;
                if (laborable && YearMonth.from(d).equals(periodo) && !d.isBefore(desde) && !d.isAfter(hasta)) {
                    dias.add(d);
                }
            }
        }
        return dias.size();
    }

    // ---- Internos ----

    private Ausencia nueva(Trabajador t, AusenciaRequest datos, String usuario) {
        if (!t.estaActivo()) {
            throw new ReglaNegocioException(t.getNombres() + " está cesado");
        }
        if (datos.hasta().isBefore(datos.desde())) {
            throw new IllegalArgumentException("La fecha final no puede ser anterior a la inicial");
        }
        int dias = (int) (datos.hasta().toEpochDay() - datos.desde().toEpochDay()) + 1;
        if (dias > MAX_DIAS) {
            throw new IllegalArgumentException("Una sola ausencia no puede pasar de " + MAX_DIAS + " días");
        }
        if (t.getFechaIngreso() != null && datos.desde().isBefore(t.getFechaIngreso())) {
            throw new IllegalArgumentException("La ausencia empieza antes del ingreso del trabajador");
        }
        List<Ausencia> cruces = ausenciaRepository.buscarCruces(t.getId(), VIGENTES, datos.desde(), datos.hasta());
        if (!cruces.isEmpty()) {
            Ausencia c = cruces.getFirst();
            throw new ReglaNegocioException("Se cruza con " + c.getTipo().texto().toLowerCase() + " del "
                    + c.getDesde().format(FECHA) + " al " + c.getHasta().format(FECHA)
                    + (c.getEstado() == Ausencia.Estado.PENDIENTE ? " (pendiente)" : ""));
        }
        if (datos.tipo() == Ausencia.Tipo.VACACIONES) {
            SaldoVacaciones s = saldo(t.getId(), datos.desde().getYear());
            if (dias > s.disponibles()) {
                throw new ReglaNegocioException("Pide " + dias + " días de vacaciones y quedan " + s.disponibles()
                        + " disponibles en " + s.anio());
            }
        }
        Ausencia a = new Ausencia();
        a.setTrabajadorId(t.getId());
        a.setTipo(datos.tipo());
        a.setDesde(datos.desde());
        a.setHasta(datos.hasta());
        a.setMotivo(limpio(datos.motivo()));
        a.setSolicitadaPor(usuario);
        a.setSolicitadaEn(LocalDateTime.now(reloj));
        return a;
    }

    private Ausencia obtener(Long id) {
        return ausenciaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la ausencia " + id));
    }

    private List<AusenciaResponse> mapear(List<Ausencia> lista) {
        Map<Long, Trabajador> fichas = trabajadorRepository.findAllById(
                        lista.stream().map(Ausencia::getTrabajadorId).distinct().toList())
                .stream().collect(Collectors.toMap(Trabajador::getId, Function.identity()));
        return lista.stream().map(a -> {
            Trabajador t = fichas.get(a.getTrabajadorId());
            return new AusenciaResponse(a.getId(), a.getTrabajadorId(), t == null ? null : t.getNombres(),
                    t == null ? null : t.getArea(), a.getTipo(), a.getTipo().texto(), a.getTipo().conGoce(),
                    a.getDesde(), a.getHasta(), a.dias(), a.getMotivo(), a.getEstado(), a.getSolicitadaPor(),
                    a.getSolicitadaEn(), a.getResueltaPor(), a.getResueltaEn(), a.getComentario());
        }).toList();
    }

    private static String limpio(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
