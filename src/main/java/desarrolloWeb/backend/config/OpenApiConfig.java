package desarrolloWeb.backend.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/* Swagger UI en http://localhost:8080/swagger-ui.html
   Lista todas las APIs por módulo, con sus validaciones, y permite probarlas.
   Para las protegidas: POST /api/auth/login, copiar el token y pegarlo en el botón «Authorize». */
@Configuration
public class OpenApiConfig {

    private static final String JWT = "jwt";

    @Bean
    public OpenAPI documentacionApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Nexo · API de gestión empresarial")
                        .version("1.0")
                        .description("""
                                API REST del sistema: personal y asistencia, planillas, ventas con facturación electrónica,
                                inventario, compras, finanzas y tributos.

                                **Cómo probarla:**
                                1. Abre `POST /api/auth/login` (auth-controller), pulsa *Execute* con `{"usuario": "admin", "clave": "Admin123"}`.
                                2. Copia el `token` de la respuesta.
                                3. Pulsa **Authorize** (arriba a la derecha) y pégalo. Desde ahí cada petición va con tu sesión y los permisos de tu rol.

                                **Respuestas:** 200/201 correcto · 400 datos inválidos (validación) · 401 sin sesión ·
                                403 sin permiso · 404 no existe · 409 regla del negocio (p. ej. sin stock)."""))
                .components(new Components().addSecuritySchemes(JWT, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("Token que devuelve POST /api/auth/login")))
                .addSecurityItem(new SecurityRequirement().addList(JWT));
    }
}
