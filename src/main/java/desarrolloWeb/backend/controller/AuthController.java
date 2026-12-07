package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.CambiarClaveRequest;
import desarrolloWeb.backend.dto.LoginRequest;
import desarrolloWeb.backend.entity.Usuario;
import desarrolloWeb.backend.repository.UsuarioRepository;
import desarrolloWeb.backend.security.LimiteIntentosLogin;
import desarrolloWeb.backend.security.TokenService;
import desarrolloWeb.backend.security.MfaService;
import desarrolloWeb.backend.security.SesionTokenService;
import jakarta.servlet.http.HttpServletRequest;
import desarrolloWeb.backend.service.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UsuarioService usuarioService;
    private final UsuarioRepository usuarioRepository;
    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;
    private final LimiteIntentosLogin limiteIntentos;
    @Autowired(required = false)
    private MfaService mfaService;
    @Autowired(required = false)
    private SesionTokenService sesionTokenService;

    public AuthController(UsuarioService usuarioService, UsuarioRepository usuarioRepository,
                          AuthenticationManager authenticationManager, TokenService tokenService,
                          LimiteIntentosLogin limiteIntentos) {
        this.limiteIntentos = limiteIntentos;
        this.usuarioService = usuarioService;
        this.usuarioRepository = usuarioRepository;
        this.authenticationManager = authenticationManager;
        this.tokenService = tokenService;
    }

    /* Verifica usuario y contraseña una sola vez y devuelve el JWT que el frontend manda en cada petición
       (Authorization: Bearer ...). Credenciales incorrectas → 401; cuenta desactivada → 401;
       5 fallos seguidos desde la misma IP → 429 durante 15 minutos. */
    @PostMapping("/login")
    public Map<String, Object> login(@Valid @RequestBody LoginRequest datos, HttpServletRequest peticion) {
        String nombre = datos.usuario().trim();
        String ip = peticion.getRemoteAddr();
        limiteIntentos.verificar(nombre, ip);
        Authentication autenticacion;
        try {
            autenticacion = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(nombre, datos.clave()));
        } catch (AuthenticationException e) {
            limiteIntentos.fallo(nombre, ip);
            throw e;
        }
        Usuario usuario = usuarioRepository.findByUsername(autenticacion.getName()).orElseThrow();
        if (("ADMIN".equals(usuario.getRol().name()) || "CONTABILIDAD".equals(usuario.getRol().name()))
                && usuario.isMfaHabilitado()
                && (mfaService == null || !mfaService.validarLogin(usuario, datos.codigoMfa()))) {
            limiteIntentos.fallo(nombre, ip);
            throw new BadCredentialsException("Usuario, contraseña o código MFA incorrectos");
        }
        limiteIntentos.exito(nombre, ip);
        return conToken(usuario);
    }

    @PostMapping("/refresh")
    public Map<String, Object> refrescar(@RequestBody Map<String, String> body) {
        if (sesionTokenService == null) throw new IllegalStateException("La renovación de sesión no está disponible");
        SesionTokenService.Rotacion rotacion = sesionTokenService.rotar(body.get("refreshToken"));
        return conToken(rotacion.usuario(), rotacion.refreshToken());
    }

    @PostMapping("/logout")
    public Map<String, String> cerrarSesion(@RequestBody(required = false) Map<String, String> body,
                                             Authentication autenticacion) {
        if (sesionTokenService != null) {
            if (autenticacion instanceof JwtAuthenticationToken jwt && jwt.getToken().getExpiresAt() != null) {
                sesionTokenService.revocarAccess(jwt.getToken().getId(), autenticacion.getName(),
                        java.time.LocalDateTime.ofInstant(jwt.getToken().getExpiresAt(), java.time.ZoneOffset.UTC));
            }
            Long id = usuarioRepository.findByUsername(autenticacion.getName()).map(Usuario::getId).orElse(null);
            if (id != null) sesionTokenService.revocarRefresh(body == null ? null : body.get("refreshToken"), id);
        }
        return Map.of("mensaje", "La sesión fue cerrada");
    }

    @PostMapping("/mfa/iniciar")
    @PreAuthorize("hasAnyRole('ADMIN', 'CONTABILIDAD')")
    public MfaService.Inscripcion iniciarMfa(Authentication autenticacion) {
        if (mfaService == null) throw new IllegalStateException("MFA no está disponible en esta configuración");
        return mfaService.iniciar(autenticacion.getName());
    }

    @GetMapping("/mfa/estado")
    @PreAuthorize("hasAnyRole('ADMIN', 'CONTABILIDAD')")
    public MfaService.Estado estadoMfa(Authentication autenticacion) {
        if (mfaService == null) throw new IllegalStateException("MFA no está disponible en esta configuración");
        return mfaService.estado(autenticacion.getName());
    }

    @PostMapping("/mfa/confirmar")
    @PreAuthorize("hasAnyRole('ADMIN', 'CONTABILIDAD')")
    public Map<String, String> confirmarMfa(@RequestBody Map<String, String> body, Authentication autenticacion) {
        if (mfaService == null) throw new IllegalStateException("MFA no está disponible en esta configuración");
        mfaService.confirmar(autenticacion.getName(), body.get("codigo"));
        return Map.of("mensaje", "MFA quedó habilitado para esta cuenta");
    }

    /* El usuario cambia su propia contraseña. Sus otras sesiones se cierran; esta recibe un token nuevo. */
    @PutMapping("/clave")
    public Map<String, Object> cambiarClave(@Valid @RequestBody CambiarClaveRequest datos, Authentication autenticacion) {
        return conToken(usuarioService.cambiarMiClave(autenticacion.getName(), datos.claveActual(), datos.claveNueva()));
    }

    private Map<String, Object> conToken(Usuario usuario) {
        String refresh = sesionTokenService == null ? null : sesionTokenService.emitir(usuario);
        return conToken(usuario, refresh);
    }

    private Map<String, Object> conToken(Usuario usuario, String refresh) {
        TokenService.Token token = tokenService.emitir(usuario);
        Map<String, Object> respuesta = sesion(usuario.getUsername(), usuario.getRol().name(), usuario.getTrabajadorId());
        respuesta.put("token", token.valor());
        respuesta.put("expiraEn", token.expiraEn().toString());
        if (refresh != null) respuesta.put("refreshToken", refresh);
        return respuesta;
    }

    /* Datos de la sesión: usuario, rol y, si la cuenta pertenece a un trabajador, su id (habilita "Mi espacio") */
    @GetMapping("/me")
    public Map<String, Object> obtenerUsuario(Authentication autenticacion) {
        String autoridad = autenticacion.getAuthorities().iterator().next().getAuthority();
        return sesion(autenticacion.getName(), autoridad.replace("ROLE_", ""),
                usuarioService.trabajadorDe(autenticacion.getName()));
    }

    private static Map<String, Object> sesion(String usuario, String rol, Long trabajadorId) {
        Map<String, Object> datos = new HashMap<>();
        datos.put("usuario", usuario);
        datos.put("rol", rol);
        datos.put("trabajadorId", trabajadorId);
        return datos;
    }
}
