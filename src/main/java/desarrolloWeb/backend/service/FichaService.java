package desarrolloWeb.backend.service;

import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.entity.Usuario;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/* Ficha de trabajador ligada a la cuenta que inició sesión ("Mi espacio") */
@Service
public class FichaService {

    private final UsuarioRepository usuarioRepository;
    private final TrabajadorRepository trabajadorRepository;

    public FichaService(UsuarioRepository usuarioRepository, TrabajadorRepository trabajadorRepository) {
        this.usuarioRepository = usuarioRepository;
        this.trabajadorRepository = trabajadorRepository;
    }

    /* Lanza 409 si la cuenta no tiene ficha */
    @Transactional(readOnly = true)
    public Trabajador de(String username) {
        return buscar(username).orElseThrow(() -> new ReglaNegocioException(
                "Tu cuenta no está vinculada a una ficha de trabajador. Pídele a RRHH o al administrador que la vincule."));
    }

    @Transactional(readOnly = true)
    public Optional<Trabajador> buscar(String username) {
        return usuarioRepository.findByUsername(username)
                .map(Usuario::getTrabajadorId)
                .flatMap(trabajadorRepository::findById);
    }
}
