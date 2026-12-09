package desarrolloWeb.backend.service;

import desarrolloWeb.backend.entity.SolicitudIdempotente;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.SolicitudIdempotenteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

/* Idempotencia de la emisión: guarda qué venta produjo cada Idempotency-Key del usuario. Si la misma clave
   vuelve con el mismo cuerpo se devuelve la venta original; si el cuerpo cambió se rechaza. Las claves se
   conservan 48 h y se borran por madrugada para no crecer sin límite. */
@Service
public class IdempotenciaService {

    private static final Logger log = LoggerFactory.getLogger(IdempotenciaService.class);
    static final int MAX_CLAVE = 100;
    private static final String USUARIO_ANONIMO = "anonimo";

    private final SolicitudIdempotenteRepository repository;
    private final int horasRetencion;
    private final Clock reloj;

    @Autowired
    public IdempotenciaService(SolicitudIdempotenteRepository repository,
                               @Value("${ventas.idempotencia.retencion-horas:48}") int horasRetencion) {
        this(repository, horasRetencion, Clock.system(PortalService.ZONA));
    }

    IdempotenciaService(SolicitudIdempotenteRepository repository, int horasRetencion, Clock reloj) {
        this.repository = repository;
        this.horasRetencion = horasRetencion;
        this.reloj = reloj;
    }

    /* Venta ya creada con esta clave, si la solicitud está vigente y el cuerpo es el mismo */
    @Transactional
    public Optional<Long> buscarVenta(String clave, String usuario, String huella) {
        return buscarRecurso(clave, usuario, huella, "VENTA");
    }

    @Transactional
    public Optional<Long> buscarRecurso(String clave, String usuario, String huella, String tipo) {
        String claveLimpia = validarClave(clave);
        Optional<SolicitudIdempotente> encontrada =
                repository.findByUsuarioAndClave(usuario(usuario), claveLimpia);
        if (encontrada.isEmpty()) {
            return Optional.empty();
        }
        SolicitudIdempotente solicitud = encontrada.get();
        if (!tipo.equals(solicitud.getRecursoTipo())) {
            throw new ReglaNegocioException("La Idempotency-Key " + claveLimpia
                    + " ya se usó para otra operación; usa una clave nueva");
        }
        if (!solicitud.getExpiraEn().isAfter(LocalDateTime.now(reloj))) {
            // La retención venció: la clave se puede reutilizar como si fuera nueva.
            // Se fuerza el DELETE antes del INSERT de la nueva reserva (Hibernate inserta antes de borrar).
            repository.delete(solicitud);
            repository.flush();
            return Optional.empty();
        }
        if (!solicitud.getHuella().equals(huella)) {
            throw new ReglaNegocioException("La Idempotency-Key " + claveLimpia
                    + " ya se usó con otra solicitud; usa una clave nueva");
        }
        if (solicitud.getRecursoId() == null) {
            throw new ReglaNegocioException("La solicitud con esa Idempotency-Key todavía está en proceso");
        }
        return Optional.of(solicitud.getRecursoId());
    }

    /* Reserva la clave al inicio de la transacción: dos peticiones simultáneas con la misma clave chocan
       contra el UNIQUE y solo una sigue; la otra recibe 409 sin llegar a emitir nada. Si la venta falla,
       el rollback borra la reserva y el cliente puede reintentar. */
    @Transactional
    public void reclamar(String clave, String usuario, String huella) {
        reclamar(clave, usuario, huella, "VENTA");
    }

    @Transactional
    public void reclamar(String clave, String usuario, String huella, String tipo) {
        String claveLimpia = validarClave(clave);
        LocalDateTime ahora = LocalDateTime.now(reloj);
        SolicitudIdempotente solicitud = new SolicitudIdempotente(claveLimpia, usuario(usuario), huella, null,
                ahora, ahora.plusHours(horasRetencion));
        solicitud.setRecursoTipo(tipo);
        repository.saveAndFlush(solicitud);
    }

    /* Vincula la venta creada con la clave reservada */
    @Transactional
    public void completar(String clave, String usuario, Long ventaId) {
        completarRecurso(clave, usuario, "VENTA", ventaId);
    }

    @Transactional
    public void completarRecurso(String clave, String usuario, String tipo, Long recursoId) {
        String claveLimpia = validarClave(clave);
        repository.findByUsuarioAndClave(usuario(usuario), claveLimpia).ifPresent(solicitud -> {
            solicitud.setRecursoId(recursoId);
            if ("VENTA".equals(tipo)) solicitud.setVentaId(recursoId);
            repository.save(solicitud);
        });
    }

    @Scheduled(cron = "${ventas.idempotencia.limpieza-cron:0 15 4 * * *}", zone = "America/Lima")
    @Transactional
    public int limpiarExpiradas() {
        if (horasRetencion <= 0) {
            return 0;
        }
        int borradas = repository.borrarExpiradas(LocalDateTime.now(reloj));
        if (borradas > 0) {
            log.info("Se borraron {} claves de idempotencia vencidas", borradas);
        }
        return borradas;
    }

    private static String validarClave(String clave) {
        if (clave == null || clave.isBlank()) {
            throw new IllegalArgumentException("La Idempotency-Key no puede estar vacía");
        }
        String limpia = clave.trim();
        if (limpia.length() > MAX_CLAVE) {
            throw new IllegalArgumentException("La Idempotency-Key admite hasta " + MAX_CLAVE + " caracteres");
        }
        return limpia;
    }

    private static String usuario(String usuario) {
        return usuario == null || usuario.isBlank() ? USUARIO_ANONIMO : usuario.trim();
    }
}
