package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.RostroDtos.MarcacionPorVerificar;
import desarrolloWeb.backend.dto.RostroDtos.MiRostro;
import desarrolloWeb.backend.dto.RostroDtos.RegistrarRostroRequest;
import desarrolloWeb.backend.dto.RostroDtos.RostroPendiente;
import desarrolloWeb.backend.entity.Marcacion;
import desarrolloWeb.backend.entity.RostroTrabajador;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.MarcacionRepository;
import desarrolloWeb.backend.repository.RostroTrabajadorRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.util.FotoMarcacion;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/* Verificación facial de la asistencia.
   El navegador (face-api.js) calcula un descriptor de 128 números del rostro; aquí se compara con el del rostro de
   referencia aprobado por RRHH (distancia euclidiana). Menos de 0.5 = la misma persona → VERIFICADA.
   Cualquier duda (sin referencia, sin rostro, no coincide) deja la marcación PENDIENTE: RRHH la revisa con las dos
   fotos y la aprueba o la rechaza. Mientras está pendiente no cuenta para la asistencia ni la planilla. */
@Service
public class RostroService {

    /* Umbral habitual de face-api.js para considerar dos rostros como la misma persona */
    public static final double UMBRAL = 0.5;

    public record Resultado(String verificacion, BigDecimal distancia, String motivo) {
    }

    private final RostroTrabajadorRepository rostroRepository;
    private final TrabajadorRepository trabajadorRepository;
    private final MarcacionRepository marcacionRepository;
    private final FichaService fichaService;

    public RostroService(RostroTrabajadorRepository rostroRepository, TrabajadorRepository trabajadorRepository,
                         MarcacionRepository marcacionRepository, FichaService fichaService) {
        this.rostroRepository = rostroRepository;
        this.trabajadorRepository = trabajadorRepository;
        this.marcacionRepository = marcacionRepository;
        this.fichaService = fichaService;
    }

    // ---- Mi espacio ----

    @Transactional
    public MiRostro registrarMio(String username, RegistrarRostroRequest datos) {
        Trabajador yo = fichaService.de(username);
        byte[] foto = FotoMarcacion.validar(datos.foto());
        RostroTrabajador r = rostroRepository.findById(yo.getId()).orElseGet(RostroTrabajador::new);
        LocalDateTime ahora = ahora();
        r.setTrabajadorId(yo.getId());
        r.setFoto(foto);
        r.setDescriptor(aJson(datos.descriptor()));
        r.setConsentimientoEn(ahora);
        r.setRegistradoEn(ahora);
        // Cada foto nueva vuelve a revisión
        r.setEstado(RostroTrabajador.Estado.PENDIENTE);
        r.setRevisadoPor(null);
        r.setRevisadoEn(null);
        r.setMotivoRechazo(null);
        rostroRepository.save(r);
        return miRostro(r);
    }

    @Transactional(readOnly = true)
    public Optional<MiRostro> mio(String username) {
        return rostroRepository.findById(fichaService.de(username).getId()).map(RostroService::miRostro);
    }

    // ---- Verificación al marcar ----

    @Transactional(readOnly = true)
    public Resultado verificar(Long trabajadorId, List<Double> descriptor) {
        Optional<RostroTrabajador> ref = rostroRepository.findById(trabajadorId)
                .filter(r -> r.getEstado() == RostroTrabajador.Estado.APROBADO);
        if (ref.isEmpty()) {
            return new Resultado("PENDIENTE", null, "Sin rostro de referencia aprobado por RRHH");
        }
        if (descriptor == null || descriptor.size() != 128) {
            return new Resultado("PENDIENTE", null, "No se detectó un rostro en la foto");
        }
        double d = distancia(deJson(ref.get().getDescriptor()), descriptor);
        BigDecimal dist = BigDecimal.valueOf(d).setScale(4, RoundingMode.HALF_UP);
        return d < UMBRAL ? new Resultado("VERIFICADA", dist, null)
                : new Resultado("PENDIENTE", dist, "El rostro no coincide con el registrado");
    }

    // ---- RRHH ----

    @Transactional(readOnly = true)
    public List<RostroPendiente> rostros() {
        Map<Long, Trabajador> fichas = trabajadorRepository.findAll().stream()
                .collect(Collectors.toMap(Trabajador::getId, Function.identity()));
        return rostroRepository.findAll().stream()
                .filter(r -> fichas.containsKey(r.getTrabajadorId()))
                .sorted(Comparator.comparing((RostroTrabajador r) -> r.getEstado() != RostroTrabajador.Estado.PENDIENTE)
                        .thenComparing(RostroTrabajador::getRegistradoEn))
                .map(r -> {
                    Trabajador t = fichas.get(r.getTrabajadorId());
                    return new RostroPendiente(t.getId(), t.getNombres(), t.getDocumentoIdentidad(), t.getArea(),
                            r.getEstado(), r.getRegistradoEn());
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public byte[] foto(Long trabajadorId) {
        return rostroRepository.findById(trabajadorId).map(RostroTrabajador::getFoto)
                .orElseThrow(() -> new RecursoNoEncontradoException("El trabajador no registró su rostro"));
    }

    @Transactional
    public void resolverRostro(Long trabajadorId, boolean aprobar, String motivo, String usuario) {
        RostroTrabajador r = rostroRepository.findById(trabajadorId)
                .orElseThrow(() -> new RecursoNoEncontradoException("El trabajador no registró su rostro"));
        if (!aprobar && (motivo == null || motivo.isBlank())) {
            throw new IllegalArgumentException("Explica por qué se rechaza la foto (p. ej. no se ve bien el rostro)");
        }
        r.setEstado(aprobar ? RostroTrabajador.Estado.APROBADO : RostroTrabajador.Estado.RECHAZADO);
        r.setMotivoRechazo(aprobar ? null : motivo.trim());
        r.setRevisadoPor(usuario);
        r.setRevisadoEn(ahora());
    }

    @Transactional(readOnly = true)
    public List<MarcacionPorVerificar> porVerificar() {
        Map<Long, Trabajador> fichas = trabajadorRepository.findAll().stream()
                .collect(Collectors.toMap(Trabajador::getId, Function.identity()));
        Set<Long> conReferencia = rostroRepository.findByEstado(RostroTrabajador.Estado.APROBADO).stream()
                .map(RostroTrabajador::getTrabajadorId).collect(Collectors.toSet());
        return marcacionRepository.findByVerificacionOrderByFechaHoraAsc("PENDIENTE").stream()
                .map(m -> {
                    Trabajador t = fichas.get(m.getTrabajadorId());
                    return new MarcacionPorVerificar(m.getId(), m.getTrabajadorId(), t == null ? "#" + m.getTrabajadorId() : t.getNombres(),
                            t == null ? null : t.getDocumentoIdentidad(), m.getFechaHora(), m.getTipo().name(),
                            m.getVerificacionMotivo(), m.getDistanciaFacial(), m.getFotoId(), conReferencia.contains(m.getTrabajadorId()));
                })
                .toList();
    }

    @Transactional
    public void resolverMarcacion(Long marcacionId, boolean aprobar, String usuario) {
        Marcacion m = marcacionRepository.findById(marcacionId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la marcación " + marcacionId));
        if (!"PENDIENTE".equals(m.getVerificacion())) {
            throw new ReglaNegocioException("La marcación ya fue revisada");
        }
        m.setVerificacion(aprobar ? "VERIFICADA" : "RECHAZADA");
        m.setRevisadaPor(usuario);
        m.setRevisadaEn(ahora());
    }

    public long rostrosPendientes() {
        return rostroRepository.countByEstado(RostroTrabajador.Estado.PENDIENTE);
    }

    public long marcacionesPendientes() {
        return marcacionRepository.countByVerificacion("PENDIENTE");
    }

    // ---- Internos ----

    static double distancia(List<Double> a, List<Double> b) {
        double suma = 0;
        for (int i = 0; i < a.size(); i++) {
            double d = a.get(i) - b.get(i);
            suma += d * d;
        }
        return Math.sqrt(suma);
    }

    private static String aJson(List<Double> valores) {
        return valores.stream().map(v -> BigDecimal.valueOf(v).setScale(6, RoundingMode.HALF_UP).toPlainString())
                .collect(Collectors.joining(",", "[", "]"));
    }

    private static List<Double> deJson(String json) {
        String limpio = json.replace("[", "").replace("]", "").trim();
        return limpio.isEmpty() ? List.of() : java.util.Arrays.stream(limpio.split(",")).map(String::trim).map(Double::valueOf).toList();
    }

    private static MiRostro miRostro(RostroTrabajador r) {
        return new MiRostro(r.getEstado(), r.getRegistradoEn(), r.getMotivoRechazo());
    }

    private static LocalDateTime ahora() {
        return LocalDateTime.now(PortalService.ZONA);
    }
}
