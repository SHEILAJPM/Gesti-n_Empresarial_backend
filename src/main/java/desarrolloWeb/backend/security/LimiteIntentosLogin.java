package desarrolloWeb.backend.security;

import desarrolloWeb.backend.exception.DemasiadosIntentosException;
import desarrolloWeb.backend.entity.IntentoLogin;
import desarrolloWeb.backend.repository.IntentoLoginRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/* Frena a quien prueba contraseñas: tras 5 fallos seguidos del mismo usuario desde la misma IP,
   el login queda bloqueado 15 minutos. Se guarda en memoria (se reinicia con el servidor). */
@Component
public class LimiteIntentosLogin {

    static final int MAXIMO_FALLOS = 5;
    static final Duration BLOQUEO = Duration.ofMinutes(15);

    private final Map<String, IntentoLogin> memoriaAislada = new ConcurrentHashMap<>();
    private final IntentoLoginRepository repository;
    private final Clock reloj;

    @Autowired
    public LimiteIntentosLogin(IntentoLoginRepository repository) {
        this(repository, Clock.systemUTC());
    }

    public LimiteIntentosLogin() {
        this(null, Clock.systemUTC());
    }

    LimiteIntentosLogin(Clock reloj) {
        this(null, reloj);
    }

    private LimiteIntentosLogin(IntentoLoginRepository repository, Clock reloj) {
        this.repository = repository;
        this.reloj = reloj;
    }

    @Transactional
    public void verificar(String usuario, String ip) {
        String clave = clave(usuario, ip);
        IntentoLogin r = obtener(clave);
        if (r != null && r.getBloqueadoHasta() != null) {
            Duration resta = Duration.between(LocalDateTime.now(reloj), r.getBloqueadoHasta());
            if (!resta.isNegative()) {
                long minutos = Math.max(1, (resta.toSeconds() + 59) / 60);
                throw new DemasiadosIntentosException("Demasiados intentos fallidos. Vuelve a intentarlo en "
                        + minutos + (minutos == 1 ? " minuto." : " minutos."));
            }
            eliminar(clave);
        }
    }

    @Transactional
    public void fallo(String usuario, String ip) {
        String clave = clave(usuario, ip);
        IntentoLogin r = obtener(clave);
        if (r == null) {
            r = new IntentoLogin();
            r.setClave(clave);
            r.setFallos(0);
        }
        int fallos = r.getFallos() + 1;
        r.setFallos(fallos);
        r.setBloqueadoHasta(fallos >= MAXIMO_FALLOS ? LocalDateTime.now(reloj).plus(BLOQUEO) : null);
        r.setActualizadoEn(LocalDateTime.now(reloj));
        guardar(r);
    }

    @Transactional
    public void exito(String usuario, String ip) {
        eliminar(clave(usuario, ip));
    }

    private IntentoLogin obtener(String clave) {
        return repository == null ? memoriaAislada.get(clave) : repository.findById(clave).orElse(null);
    }

    private void guardar(IntentoLogin intento) {
        if (repository == null) memoriaAislada.put(intento.getClave(), intento);
        else repository.save(intento);
    }

    private void eliminar(String clave) {
        if (repository == null) memoriaAislada.remove(clave);
        else repository.deleteById(clave);
    }

    private static String clave(String usuario, String ip) {
        return usuario.trim().toLowerCase(Locale.ROOT) + "|" + ip;
    }
}
