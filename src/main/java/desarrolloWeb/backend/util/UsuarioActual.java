package desarrolloWeb.backend.util;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/* Nombre del usuario que hace la petición (null si no hay sesión, p. ej. en tareas programadas) */
public final class UsuarioActual {

    private UsuarioActual() {
    }

    public static String nombre() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated() || a instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return a.getName();
    }
}
