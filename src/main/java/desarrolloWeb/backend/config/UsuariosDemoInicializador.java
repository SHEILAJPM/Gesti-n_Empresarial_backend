package desarrolloWeb.backend.config;

import desarrolloWeb.backend.entity.Rol;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.service.UsuarioService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/* Solo perfil local: cuentas de los roles de personal (vendedor, almacén, trabajador) para recorrer
   sus flujos. Se ligan por DNI a las fichas de db/datos-ejemplo/V13_1__datos_demo_flujos.sql. */
@Component
@Profile("local")
public class UsuariosDemoInicializador implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(UsuariosDemoInicializador.class);

    private final UsuarioService usuarioService;
    private final TrabajadorRepository trabajadorRepository;

    public UsuariosDemoInicializador(UsuarioService usuarioService, TrabajadorRepository trabajadorRepository) {
        this.usuarioService = usuarioService;
        this.trabajadorRepository = trabajadorRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        crear("vendedor1", "Vende123", Rol.VENDEDOR, "41234567");
        crear("almacen1", "Almacen123", Rol.ALMACEN, "42345678");
        crear("trabajador1", "Trabaja123", Rol.TRABAJADOR, "43456789");
    }

    private void crear(String usuario, String clave, Rol rol, String dni) {
        trabajadorRepository.findByDocumentoIdentidad(dni).ifPresentOrElse(
                t -> usuarioService.crearSiNoExiste(usuario, clave, rol, t.getId()),
                () -> log.warn("No se creó '{}': no existe la ficha con DNI {}", usuario, dni));
    }
}
