package desarrolloWeb.backend.security;

import desarrolloWeb.backend.service.BitacoraService;
import desarrolloWeb.backend.util.UsuarioActual;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/* Registra en la bitácora cada cambio hecho por la API (POST, PUT, PATCH, DELETE) y cada intento de inicio de
   sesión. Corre dentro de la cadena de seguridad, así que conoce al usuario autenticado. No guarda los cuerpos:
   solo quién, qué ruta y el resultado (las contraseñas nunca pasan por aquí). */
public class BitacoraFiltro extends OncePerRequestFilter {

    static final String RUTA_LOGIN = "/api/auth/login";
    private static final Set<String> METODOS = Set.of("POST", "PUT", "PATCH", "DELETE");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final BitacoraService bitacoraService;

    public BitacoraFiltro(BitacoraService bitacoraService) {
        this.bitacoraService = bitacoraService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/") || !METODOS.contains(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean login = RUTA_LOGIN.equals(request.getRequestURI());
        HttpServletRequest peticion = login ? new ContentCachingRequestWrapper(request, 1024) : request;
        try {
            chain.doFilter(peticion, response);
        } finally {
            String usuario = login ? usuarioDelLogin((ContentCachingRequestWrapper) peticion) : UsuarioActual.nombre();
            bitacoraService.registrar(usuario, request.getMethod(), request.getRequestURI(), response.getStatus(),
                    request.getRemoteAddr());
        }
    }

    /* Solo el nombre de usuario del cuerpo del login (la clave se descarta) */
    private static String usuarioDelLogin(ContentCachingRequestWrapper peticion) {
        try {
            JsonNode cuerpo = JSON.readTree(new String(peticion.getContentAsByteArray(), StandardCharsets.UTF_8));
            JsonNode usuario = cuerpo == null ? null : cuerpo.get("usuario");
            return usuario == null || !usuario.isString() ? null : usuario.asString().trim();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
