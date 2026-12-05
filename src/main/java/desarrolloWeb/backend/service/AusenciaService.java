package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.AusenciaDtos.AusenciaRequest;
import desarrolloWeb.backend.dto.AusenciaDtos.AusenciaResponse;
import desarrolloWeb.backend.dto.AusenciaDtos.ResolverRequest;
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
    static final int DIAS_VACACIONES_ANUALES = 30;
    private static final List<Ausencia.Estado> VIGENTES = List.of(Ausencia.Estado.PENDIENTE, Ausencia.Estado.APROBADA);
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final AusenciaRepository ausenciaRepository;
    private final TrabajadorRepository trabajadorRepository;
    private final FichaService fichaService;
    private final VacacionesService vacacionesService;
    private final desarrolloWeb.backend.repository.DocumentoAusenciaRepository documentoRepository;
    private final Clock reloj = Clock.system(PortalService.ZONA);

    // Opcional: avisos por correo (si no hay SMTP no hace nada)
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CorreoService correo;

    public AusenciaService(AusenciaRepository ausenciaRepository, TrabajadorRepository trabajadorRepository,
                           FichaService fichaService, VacacionesService vacacionesService,
                           desarrolloWeb.backend.repository.DocumentoAusenciaRepository documentoRepository) {
        this.vacacionesService = vacacionesService;
        this.documentoRepository = documentoRepository;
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
        Ausencia a = nueva(t, datos, usuario, true);
        a.setEstado(Ausencia.Estado.APROBADA);
        a.setResueltaPor(usuario);
        a.setResueltaEn(a.getSolicitadaEn());
        return mapear(List.of(guardar(a, datos))).getFirst();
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
        if (correo != null) {
            trabajadorRepository.findById(a.getTrabajadorId()).ifPresent(t -> correo.enviar(t.getCorreo(),
                    a.getTipo().texto() + (aprobar ? " aprobada" : " rechazada"),
                    "Hola " + t.getNombres() + ":\n\nTu solicitud de " + a.getTipo().texto().toLowerCase() + " del " + a.getDesde()
                            + " al " + a.getHasta() + " fue " + (aprobar ? "APROBADA" : "RECHAZADA") + " por " + usuario + "."
                            + (a.getComentario() == null ? "" : "\nComentario: " + a.getComentario())));
        }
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
        AusenciaResponse r = mapear(List.of(guardar(nueva(yo, datos, username, false), datos))).getFirst();
        if (correo != null) {
            correo.aRrhh("Nueva solicitud: " + r.tipoTexto() + " de " + yo.getNombres(),
                    yo.getNombres() + " (" + (yo.getArea() == null ? "sin área" : yo.getArea()) + ") pide " + r.tipoTexto().toLowerCase()
                            + " del " + r.desde() + " al " + r.hasta() + " (" + r.dias() + " días)."
                            + "\nRevísala en Recursos humanos > Vacaciones y permisos.");
        }
        return r;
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

    /* Vacaciones según ley: periodos, días ganados y alertas */
    @Transactional(readOnly = true)
    public VacacionesService.Resumen misVacaciones(String username) {
        return vacacionesService.resumen(fichaService.de(username));
    }

    @Transactional(readOnly = true)
    public VacacionesService.Resumen vacacionesDe(Long trabajadorId) {
        return vacacionesService.resumen(trabajadorRepository.findById(trabajadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el trabajador " + trabajadorId)));
    }

    @Transactional(readOnly = true)
    public List<VacacionesService.Resumen> rolVacacional() {
        return vacacionesService.rolVacacional();
    }

    /* Certificado del descanso médico (RRHH ve todos; el trabajador, solo los suyos) */
    @Transactional(readOnly = true)
    public desarrolloWeb.backend.entity.DocumentoAusencia documento(Long ausenciaId, String usernameSiEsPropio) {
        if (usernameSiEsPropio != null) {
            Ausencia a = obtener(ausenciaId);
            if (!a.getTrabajadorId().equals(fichaService.de(usernameSiEsPropio).getId())) {
                throw new RecursoNoEncontradoException("No tienes una solicitud con id " + ausenciaId);
            }
        }
        return documentoRepository.findById(ausenciaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("La ausencia no tiene documento adjunto"));
    }

    // ---- Para asistencia y planilla ----

    /* Ausencias aprobadas que tocan el mes, por trabajador */
    @Transactional(readOnly = true)
    public Map<Long, List<Ausencia>> aprobadasDelMes(YearMonth periodo) {
        return ausenciaRepository.buscarEnRango(List.of(Ausencia.Estado.APROBADA), periodo.atDay(1), periodo.atEndOfMonth())
                .stream().collect(Collectors.groupingBy(Ausencia::getTrabajadorId));
    }

    /* Ausencias aprobadas de un trabajador que tocan el rango */
    @Transactional(readOnly = true)
    public List<Ausencia> aprobadasEntre(Long trabajadorId, LocalDate desde, LocalDate hasta) {
        return ausenciaRepository.buscarCruces(trabajadorId, List.of(Ausencia.Estado.APROBADA), desde, hasta);
    }

    /* Días del mes cubiertos por alguna ausencia aprobada (no son faltas). La hora de lactancia no cuenta: ese día trabaja. */
    public static Set<LocalDate> diasJustificados(List<Ausencia> ausencias, YearMonth periodo) {
        Set<LocalDate> dias = new HashSet<>();
        for (Ausencia a : ausencias) {
            if (!a.getTipo().ausente()) continue;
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

    private Ausencia nueva(Trabajador t, AusenciaRequest datos, String usuario, boolean porRrhh) {
        if (!t.estaActivo()) {
            throw new ReglaNegocioException(t.getNombres() + " está cesado");
        }
        if (datos.hasta().isBefore(datos.desde())) {
            throw new IllegalArgumentException("La fecha final no puede ser anterior a la inicial");
        }
        int dias = (int) (datos.hasta().toEpochDay() - datos.desde().toEpochDay()) + 1;
        if (dias > datos.tipo().maxDias()) {
            throw new IllegalArgumentException(datos.tipo().texto() + ": máximo " + datos.tipo().maxDias()
                    + " días por solicitud (" + datos.tipo().ley() + ")");
        }
        if (datos.tipo() == Ausencia.Tipo.FAMILIAR_GRAVE) {
            int usados = diasDelAnio(t.getId(), Ausencia.Tipo.FAMILIAR_GRAVE, datos.desde().getYear());
            if (usados + dias > Ausencia.Tipo.FAMILIAR_GRAVE.maxDias()) {
                throw new ReglaNegocioException("La licencia por familiar grave es de hasta 7 días al año (Ley 30012); en "
                        + datos.desde().getYear() + " ya usó " + usados + ". Los días adicionales pueden compensarse con vacaciones.");
            }
        }
        if (t.getFechaIngreso() != null && datos.desde().isBefore(t.getFechaIngreso())) {
            throw new IllegalArgumentException("La ausencia empieza antes del ingreso del trabajador");
        }
        // La hora de lactancia no es una ausencia: no choca con vacaciones ni otras licencias, solo con otra lactancia
        List<Ausencia> cruces = ausenciaRepository.buscarCruces(t.getId(), VIGENTES, datos.desde(), datos.hasta()).stream()
                .filter(c -> c.getTipo().ausente() == datos.tipo().ausente())
                .toList();
        if (!cruces.isEmpty()) {
            Ausencia c = cruces.getFirst();
            throw new ReglaNegocioException("Se cruza con " + c.getTipo().texto().toLowerCase() + " del "
                    + c.getDesde().format(FECHA) + " al " + c.getHasta().format(FECHA)
                    + (c.getEstado() == Ausencia.Estado.PENDIENTE ? " (pendiente)" : ""));
        }
        if (datos.tipo() == Ausencia.Tipo.VACACIONES) {
            vacacionesService.validarSolicitud(t, datos.desde(), datos.hasta(), porRrhh);
        }
        if (datos.tipo().requiereDocumento() && (datos.documento() == null || datos.documento().isBlank())) {
            throw new IllegalArgumentException("Adjunta el sustento de la " + datos.tipo().texto().toLowerCase() + ": "
                    + sustento(datos.tipo()) + " (PDF o foto)");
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

    /* Guarda la ausencia y, si trae, su documento sustentatorio */
    private Ausencia guardar(Ausencia a, AusenciaRequest datos) {
        Archivo archivo = datos.documento() == null || datos.documento().isBlank() ? null : archivo(datos);
        Ausencia guardada = ausenciaRepository.save(a);
        if (archivo != null) {
            documentoRepository.save(new desarrolloWeb.backend.entity.DocumentoAusencia(guardada.getId(), archivo.nombre(),
                    archivo.tipo(), archivo.bytes(), LocalDateTime.now(reloj)));
        }
        return guardada;
    }

    private record Archivo(String nombre, String tipo, byte[] bytes) {
    }

    static final int MAX_DOCUMENTO = 5 * 1024 * 1024;

    /* Acepta "data:<tipo>;base64,..." o Base64 puro; solo PDF, JPG o PNG de hasta 5 MB (se revisa el contenido real) */
    private static Archivo archivo(AusenciaRequest datos) {
        String base64 = datos.documento().trim();
        int coma = base64.indexOf(',');
        if (base64.startsWith("data:") && coma > 0) base64 = base64.substring(coma + 1);
        byte[] bytes;
        try {
            bytes = java.util.Base64.getDecoder().decode(base64.replaceAll("\\s", ""));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("El documento está dañado: vuelve a adjuntarlo");
        }
        if (bytes.length == 0) throw new IllegalArgumentException("El documento está vacío");
        if (bytes.length > MAX_DOCUMENTO) throw new IllegalArgumentException("El documento pesa más de 5 MB");
        String tipo;
        if (bytes.length > 4 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F') tipo = "application/pdf";
        else if (bytes.length > 3 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8) tipo = "image/jpeg";
        else if (bytes.length > 4 && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') tipo = "image/png";
        else throw new IllegalArgumentException("El documento debe ser PDF, JPG o PNG");
        String nombre = datos.documentoNombre() == null || datos.documentoNombre().isBlank() ? "documento" : datos.documentoNombre().trim();
        return new Archivo(nombre.length() > 150 ? nombre.substring(0, 150) : nombre, tipo, bytes);
    }

    private Ausencia obtener(Long id) {
        return ausenciaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la ausencia " + id));
    }

    private List<AusenciaResponse> mapear(List<Ausencia> lista) {
        Map<Long, Trabajador> fichas = trabajadorRepository.findAllById(
                        lista.stream().map(Ausencia::getTrabajadorId).distinct().toList())
                .stream().collect(Collectors.toMap(Trabajador::getId, Function.identity()));
        Map<Long, String> documentos = new java.util.HashMap<>();
        if (!lista.isEmpty()) {
            for (Object[] f : documentoRepository.nombres(lista.stream().map(Ausencia::getId).toList())) {
                documentos.put((Long) f[0], (String) f[1]);
            }
        }
        // Descanso médico: desde el día 21 del año lo paga EsSalud (subsidio por incapacidad temporal)
        Map<String, Integer> medicoPorAnio = new java.util.HashMap<>();
        return lista.stream().map(a -> {
            Trabajador t = fichas.get(a.getTrabajadorId());
            boolean subsidio = a.getTipo() == Ausencia.Tipo.MATERNIDAD || a.getTipo() == Ausencia.Tipo.DESCANSO_MEDICO
                    && diasMedicoDelAnio(a.getTrabajadorId(), a.getDesde().getYear(), a.getHasta(), medicoPorAnio) > 20;
            return new AusenciaResponse(a.getId(), a.getTrabajadorId(), t == null ? null : t.getNombres(),
                    t == null ? null : t.getArea(), a.getTipo(), a.getTipo().texto(), a.getTipo().conGoce(),
                    a.getDesde(), a.getHasta(), a.dias(), a.getMotivo(), a.getEstado(), a.getSolicitadaPor(),
                    a.getSolicitadaEn(), a.getResueltaPor(), a.getResueltaEn(), a.getComentario(),
                    documentos.get(a.getId()), subsidio);
        }).toList();
    }

    /* Días de descanso médico aprobados o pendientes del trabajador en el año, hasta la fecha indicada */
    private int diasMedicoDelAnio(Long trabajadorId, int anio, LocalDate hasta, Map<String, Integer> cache) {
        return cache.computeIfAbsent(trabajadorId + "-" + anio + "-" + hasta, k -> ausenciaRepository
                .buscarCruces(trabajadorId, VIGENTES, LocalDate.of(anio, 1, 1), hasta).stream()
                .filter(x -> x.getTipo() == Ausencia.Tipo.DESCANSO_MEDICO)
                .mapToInt(x -> {
                    LocalDate d = x.getDesde().getYear() < anio ? LocalDate.of(anio, 1, 1) : x.getDesde();
                    LocalDate h = x.getHasta().isAfter(hasta) ? hasta : x.getHasta();
                    return (int) (h.toEpochDay() - d.toEpochDay()) + 1;
                }).sum());
    }

    /* Días del tipo indicado (aprobados o pendientes) que el trabajador tiene en el año calendario */
    private int diasDelAnio(Long trabajadorId, Ausencia.Tipo tipo, int anio) {
        LocalDate ini = LocalDate.of(anio, 1, 1);
        LocalDate fin = LocalDate.of(anio, 12, 31);
        return ausenciaRepository.buscarCruces(trabajadorId, VIGENTES, ini, fin).stream()
                .filter(a -> a.getTipo() == tipo)
                .mapToInt(a -> {
                    LocalDate d = a.getDesde().isBefore(ini) ? ini : a.getDesde();
                    LocalDate h = a.getHasta().isAfter(fin) ? fin : a.getHasta();
                    return (int) (h.toEpochDay() - d.toEpochDay()) + 1;
                }).sum();
    }

    /* Qué documento sustenta cada licencia */
    static String sustento(Ausencia.Tipo tipo) {
        return switch (tipo) {
            case DESCANSO_MEDICO -> "certificado médico o CITT de EsSalud";
            case MATERNIDAD -> "CITT de EsSalud o certificado médico con la fecha probable de parto";
            case PATERNIDAD, LACTANCIA -> "acta o partida de nacimiento del hijo";
            case FAMILIAR_GRAVE -> "certificado médico del familiar y documento que acredite el parentesco";
            default -> "documento que lo sustente";
        };
    }

    /* Días de la hora de lactancia aprobada en el mes: ese día la tolerancia de entrada sube una hora */
    public static Set<LocalDate> diasLactancia(List<Ausencia> ausencias, YearMonth periodo) {
        Set<LocalDate> dias = new HashSet<>();
        for (Ausencia a : ausencias) {
            if (a.getTipo() != Ausencia.Tipo.LACTANCIA) continue;
            for (LocalDate d = a.getDesde(); !d.isAfter(a.getHasta()); d = d.plusDays(1)) {
                if (YearMonth.from(d).equals(periodo)) dias.add(d);
            }
        }
        return dias;
    }

    private static String limpio(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
