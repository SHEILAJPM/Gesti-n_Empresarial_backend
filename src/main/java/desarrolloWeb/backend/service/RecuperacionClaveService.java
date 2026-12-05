package desarrolloWeb.backend.service;

import desarrolloWeb.backend.entity.SolicitudClave;
import desarrolloWeb.backend.entity.Usuario;
import desarrolloWeb.backend.repository.SolicitudClaveRepository;
import desarrolloWeb.backend.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/* "Olvidé mi contraseña" sin correo: el pedido le aparece al administrador, que pone una clave nueva
   (Usuarios › Restablecer) y se la entrega a la persona. Al restablecerla, el pedido queda atendido. */
@Service
public class RecuperacionClaveService {

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CorreoService correo;

    public record Pendiente(Long id, Long usuarioId, String usuario, String rol, LocalDateTime solicitadaEn) {
    }

    private final SolicitudClaveRepository solicitudRepository;
    private final UsuarioRepository usuarioRepository;

    public RecuperacionClaveService(SolicitudClaveRepository solicitudRepository, UsuarioRepository usuarioRepository) {
        this.solicitudRepository = solicitudRepository;
        this.usuarioRepository = usuarioRepository;
    }

    /* Siempre responde igual exista o no la cuenta: así no sirve para averiguar qué usuarios existen */
    @Transactional
    public void solicitar(String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        usuarioRepository.findByUsername(username.trim())
                .filter(Usuario::isActivo)
                .filter(u -> !solicitudRepository.existsByUsuarioIdAndAtendidaEnIsNull(u.getId()))
                .ifPresent(u -> {
                    solicitudRepository.save(new SolicitudClave(u.getId(), LocalDateTime.now(PortalService.ZONA)));
                    if (correo != null) {
                        correo.aAdministrador("Pedido de nueva contraseña: " + u.getUsername(),
                                "El usuario " + u.getUsername() + " (" + u.getRol() + ") olvidó su contraseña."
                                        + "\nAsígnale una nueva en Sistema > Usuarios.");
                    }
                });
    }

    @Transactional(readOnly = true)
    public List<Pendiente> pendientes() {
        List<SolicitudClave> lista = solicitudRepository.findByAtendidaEnIsNullOrderBySolicitadaEnAsc();
        Map<Long, Usuario> usuarios = usuarioRepository.findAllById(lista.stream().map(SolicitudClave::getUsuarioId).toList())
                .stream().collect(Collectors.toMap(Usuario::getId, Function.identity()));
        return lista.stream()
                .filter(s -> usuarios.containsKey(s.getUsuarioId()))
                .map(s -> {
                    Usuario u = usuarios.get(s.getUsuarioId());
                    return new Pendiente(s.getId(), u.getId(), u.getUsername(), u.getRol().name(), s.getSolicitadaEn());
                })
                .toList();
    }
}
