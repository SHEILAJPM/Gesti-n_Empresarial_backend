package desarrolloWeb.backend.config;

import desarrolloWeb.backend.security.ConversorJwt;
import desarrolloWeb.backend.security.RestAccessDeniedHandler;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.http.SessionCreationPolicy;
import desarrolloWeb.backend.security.RestAuthenticationEntryPoint;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /* Solo los orígenes de cors.origenes (CORS_ORIGENES en .env, separados por coma) pueden llamar a la API desde un navegador */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${cors.origenes:http://localhost:4200}") List<String> origenes) {
        CorsConfiguration configuracion = new CorsConfiguration();
        List<String> permitidos = origenes.stream().map(String::trim).filter(o -> !o.isEmpty()).toList();
        if (permitidos.stream().anyMatch(o -> o.equals("*") || o.contains("*"))) {
            throw new IllegalStateException("CORS_ORIGENES debe listar orígenes exactos; no se permite wildcard");
        }
        configuracion.setAllowedOrigins(permitidos);
        configuracion.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuracion.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With", "Idempotency-Key"));
        configuracion.setAllowCredentials(false);
        configuracion.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/**", configuracion);
        return fuente;
    }

    /* El login usa el mismo mecanismo que HTTP Basic: UsuarioService + BCrypt */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuracion) throws Exception {
        return configuracion.getAuthenticationManager();
    }

    /* Dos formas de autenticarse:
       - Bearer <JWT>: la que usa el frontend (POST /api/auth/login). El navegador no guarda la contraseña.
       - HTTP Basic: para Postman, curl y los tests. */
    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler,
            ConversorJwt conversorJwt,
            Environment environment) throws Exception {

        RequestMatcher consolaLocal = request -> environment.acceptsProfiles(Profiles.of("local"))
                && (request.getServletPath().equals("/h2-console") || request.getServletPath().startsWith("/h2-console/"));

        http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> {})
            .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .oauth2ResourceServer(recurso -> recurso
                .jwt(jwt -> jwt.jwtAuthenticationConverter(conversorJwt))
                .authenticationEntryPoint(authenticationEntryPoint))

            .headers(headers -> headers
                .frameOptions(frame -> frame.sameOrigin())
                .contentTypeOptions(org.springframework.security.config.Customizer.withDefaults())
                .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31_536_000))
                .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'; object-src 'none'; base-uri 'self'; frame-ancestors 'self'")))

            .authorizeHttpRequests(auth -> auth

                .requestMatchers(HttpMethod.OPTIONS, "/**")
                    .permitAll()

                .requestMatchers(HttpMethod.GET, "/health")
                    .permitAll()

                .requestMatchers(consolaLocal)
                    .permitAll()

                // Swagger UI: documentación de la API. Ver la página es libre; para probar cada API hace falta el token.
                .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**")
                    .permitAll()

                // Inicio de sesión: recibe usuario y contraseña y devuelve el JWT
                .requestMatchers(HttpMethod.POST, "/api/auth/login")
                    .permitAll()

                .requestMatchers(HttpMethod.POST, "/api/auth/refresh")
                    .permitAll()

                .requestMatchers("/api/auth/me", "/api/auth/clave", "/api/auth/logout")
                    .authenticated()

                .requestMatchers("/api/auth/mfa/**")
                    .hasAnyRole("ADMIN", "CONTABILIDAD")

                // Derechos ARCO: recepción y consulta con código; solo el equipo autorizado tramita solicitudes.
                .requestMatchers(HttpMethod.POST, "/api/privacidad/arco")
                    .permitAll()
                .requestMatchers(HttpMethod.GET, "/api/privacidad/arco/seguimiento/**")
                    .permitAll()
                .requestMatchers(HttpMethod.GET, "/api/privacidad/arco")
                    .hasAnyRole("ADMIN", "RRHH")
                .requestMatchers(HttpMethod.PATCH, "/api/privacidad/arco/**")
                    .hasAnyRole("ADMIN", "RRHH")

                // "Olvidé mi contraseña": público; el pedido le llega al administrador
                .requestMatchers(HttpMethod.POST, "/api/auth/olvide-clave")
                    .permitAll()

                // Campana de avisos: cada usuario ve los de su rol
                .requestMatchers(HttpMethod.GET, "/api/notificaciones")
                    .authenticated()

                // Tareas: las asignan RRHH, los jefes de área y el administrador; el trabajador las ve en /api/mi/tareas
                .requestMatchers("/api/tareas", "/api/tareas/**")
                    .hasAnyRole("ADMIN", "RRHH", "CONTABILIDAD", "ADMINISTRACION")

                // Rostros de referencia para verificar la asistencia: los aprueba RRHH
                .requestMatchers("/api/rostros", "/api/rostros/**")
                    .hasAnyRole("ADMIN", "RRHH")

                // Vacaciones, descansos médicos y permisos: RRHH los aprueba o registra
                .requestMatchers("/api/ausencias", "/api/ausencias/**")
                    .hasAnyRole("ADMIN", "RRHH")

                // Gestión laboral: sobretiempo, adelantos, retenciones judiciales y reducción de vacaciones
                .requestMatchers("/api/sobretiempos", "/api/sobretiempos/**",
                        "/api/descuentos-programados", "/api/descuentos-programados/**",
                        "/api/acuerdos-vacacionales", "/api/acuerdos-vacacionales/**")
                    .hasAnyRole("ADMIN", "RRHH")

                // Beneficios sociales: RRHH y Contabilidad ven el cálculo; Contabilidad registra el pago
                .requestMatchers(HttpMethod.GET, "/api/beneficios/**")
                    .hasAnyRole("ADMIN", "RRHH", "CONTABILIDAD")
                .requestMatchers("/api/beneficios/**")
                    .hasAnyRole("ADMIN", "CONTABILIDAD")

                // Portal del trabajador: cada uno solo ve y marca lo suyo (el servicio exige la ficha vinculada)
                .requestMatchers("/api/mi", "/api/mi/**")
                    .authenticated()

                // Ubicación de la empresa: la consulta RRHH, la cambia solo el administrador
                .requestMatchers(HttpMethod.GET, "/api/sede", "/api/sedes")
                    .hasAnyRole("ADMIN", "RRHH")
                .requestMatchers("/api/sede")
                    .hasRole("ADMIN")

                // Proveedor de facturación electrónica activo (solo lectura, sin credenciales)
                .requestMatchers(HttpMethod.GET, "/api/facturacion/estado")
                    .hasAnyRole("ADMIN", "CONTABILIDAD", "ADMINISTRACION", "VENDEDOR", "ALMACEN")

                // Autocompletar nombre o razón social al registrar clientes, proveedores o trabajadores
                .requestMatchers(HttpMethod.GET, "/api/consultas/**")
                    .hasAnyRole("ADMIN", "RRHH", "CONTABILIDAD", "ADMINISTRACION", "VENDEDOR")

                // Contabilidad necesita la lista de trabajadores para registrar pagos
                .requestMatchers(HttpMethod.GET, "/api/personal")
                    .hasAnyRole("ADMIN", "RRHH", "CONTABILIDAD")

                .requestMatchers(
                    "/api/personal", "/api/personal/**",
                    "/api/asistencia", "/api/asistencia/**",
                    "/api/documentos", "/api/documentos/**"
                ).hasAnyRole("ADMIN", "RRHH")

                // Inventario: Almacén registra ingresos, salidas y conteos; quien vende, factura o revisa consulta el stock.
                // La lista de compras para vincular ingresos solo la ve quien recibe mercadería
                // Almacenes: los consulta quien ve el inventario; los crean o desactivan Administración y Almacén
                .requestMatchers(HttpMethod.GET, "/api/almacenes")
                    .hasAnyRole("ADMIN", "ADMINISTRACION", "CONTABILIDAD", "ALMACEN", "VENDEDOR")
                .requestMatchers("/api/almacenes", "/api/almacenes/**")
                    .hasAnyRole("ADMIN", "ADMINISTRACION", "ALMACEN")

                // Cotizaciones: las arman quienes venden; Contabilidad las consulta
                .requestMatchers(HttpMethod.GET, "/api/cotizaciones", "/api/cotizaciones/**")
                    .hasAnyRole("ADMIN", "CONTABILIDAD", "ADMINISTRACION", "VENDEDOR")
                .requestMatchers("/api/cotizaciones", "/api/cotizaciones/**")
                    .hasAnyRole("ADMIN", "ADMINISTRACION", "VENDEDOR")

                // Órdenes de compra: las piden Administración y Almacén, las aprueba Contabilidad (el servicio afina cada paso)
                .requestMatchers("/api/ordenes-compra", "/api/ordenes-compra/**")
                    .hasAnyRole("ADMIN", "ADMINISTRACION", "CONTABILIDAD", "ALMACEN")

                .requestMatchers(HttpMethod.GET, "/api/inventario/compras")
                    .hasAnyRole("ADMIN", "ADMINISTRACION", "ALMACEN")
                .requestMatchers(HttpMethod.GET, "/api/inventario", "/api/inventario/**")
                    .hasAnyRole("ADMIN", "ADMINISTRACION", "CONTABILIDAD", "ALMACEN", "VENDEDOR")
                .requestMatchers("/api/inventario", "/api/inventario/**")
                    .hasAnyRole("ADMIN", "ADMINISTRACION", "ALMACEN")

                // Catálogo de productos y servicios: lo consulta quien factura o revisa ventas, lo edita quien factura
                .requestMatchers(HttpMethod.GET, "/api/productos", "/api/productos/**")
                    .hasAnyRole("ADMIN", "CONTABILIDAD", "ADMINISTRACION", "VENDEDOR", "ALMACEN")
                .requestMatchers("/api/productos", "/api/productos/**")
                    .hasAnyRole("ADMIN", "ADMINISTRACION")

                // Guías de remisión: las emiten Administración, Almacén y los vendedores; Contabilidad las consulta
                .requestMatchers(HttpMethod.GET, "/api/guias", "/api/guias/**")
                    .hasAnyRole("ADMIN", "ADMINISTRACION", "CONTABILIDAD", "ALMACEN", "VENDEDOR")
                .requestMatchers("/api/guias", "/api/guias/**")
                    .hasAnyRole("ADMIN", "ADMINISTRACION", "ALMACEN", "VENDEDOR")

                // Cuentas por cobrar: Contabilidad registra los cobros; Administración consulta
                .requestMatchers(HttpMethod.GET, "/api/cobranzas", "/api/cobranzas/**")
                    .hasAnyRole("ADMIN", "CONTABILIDAD", "ADMINISTRACION")
                .requestMatchers("/api/cobranzas", "/api/cobranzas/**")
                    .hasAnyRole("ADMIN", "CONTABILIDAD")

                // Notas de crédito y débito: las emite quien factura y también Contabilidad (corrige comprobantes)
                .requestMatchers("/api/notas", "/api/notas/**")
                    .hasAnyRole("ADMIN", "CONTABILIDAD", "ADMINISTRACION")

                // Metas y comisiones: las fijan las áreas; Contabilidad programa el pago (el servicio lo controla)
                .requestMatchers("/api/metas", "/api/metas/**")
                    .hasAnyRole("ADMIN", "ADMINISTRACION", "CONTABILIDAD")

                // Reportes comerciales (ventas por vendedor y por producto): las áreas, no el personal de ventas
                .requestMatchers(HttpMethod.GET, "/api/ventas/reportes/por-vendedor", "/api/ventas/reportes/por-producto")
                    .hasAnyRole("ADMIN", "CONTABILIDAD", "ADMINISTRACION")

                .requestMatchers(HttpMethod.PATCH, "/api/ventas/*/anular")
                    .hasAnyRole("ADMIN", "CONTABILIDAD")
                // Reintentar la baja de un comprobante anulado: misma matriz que anular
                .requestMatchers(HttpMethod.POST, "/api/ventas/*/reintentar-baja")
                    .hasAnyRole("ADMIN", "CONTABILIDAD")
                .requestMatchers(HttpMethod.GET, "/api/ventas/bajas-pendientes")
                    .hasAnyRole("ADMIN", "CONTABILIDAD")
                // Almacén no ve ventas ni clientes (precios, montos): trabaja con su lista de despacho
                .requestMatchers(HttpMethod.GET, "/api/despachos", "/api/despachos/**")
                    .hasAnyRole("ADMIN", "ADMINISTRACION", "ALMACEN", "VENDEDOR")
                // Alistar pedidos con el escáner: Almacén (y Administración)
                .requestMatchers("/api/despachos/**")
                    .hasAnyRole("ADMIN", "ADMINISTRACION", "ALMACEN")
                .requestMatchers(HttpMethod.GET,
                    "/api/ventas", "/api/ventas/**",
                    "/api/clientes", "/api/clientes/**"
                ).hasAnyRole("ADMIN", "CONTABILIDAD", "ADMINISTRACION", "VENDEDOR")
                // El vendedor emite boletas y facturas (y reintenta el envío a SUNAT) y registra clientes nuevos;
                // editar o borrar clientes y anular ventas queda para Administración/Contabilidad
                .requestMatchers(HttpMethod.POST, "/api/ventas", "/api/ventas/*/sunat/reenviar", "/api/clientes")
                    .hasAnyRole("ADMIN", "ADMINISTRACION", "VENDEDOR")
                .requestMatchers(
                    "/api/ventas", "/api/ventas/**",
                    "/api/clientes", "/api/clientes/**"
                ).hasAnyRole("ADMIN", "ADMINISTRACION")

                .requestMatchers(HttpMethod.GET,
                    "/api/compras", "/api/compras/**",
                    "/api/proveedores", "/api/proveedores/**"
                ).hasAnyRole("ADMIN", "ADMINISTRACION", "CONTABILIDAD")
                // Contabilidad registra y valida las facturas de compra (crédito fiscal)
                .requestMatchers(
                    "/api/compras", "/api/compras/**",
                    "/api/proveedores", "/api/proveedores/**"
                ).hasAnyRole("ADMIN", "ADMINISTRACION", "CONTABILIDAD")

                .requestMatchers(HttpMethod.PUT, "/api/tributario/configuracion/**")
                    .hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/tributario/parametros")
                    .hasAnyRole("ADMIN", "CONTABILIDAD")
                .requestMatchers("/api/tributario/parametros", "/api/tributario/parametros/**")
                    .hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/tributario/sire/periodos/*/*/reabrir")
                    .hasRole("ADMIN")
                .requestMatchers("/api/tributario", "/api/tributario/**")
                    .hasAnyRole("ADMIN", "CONTABILIDAD")

                // Planilla: RRHH la genera, Contabilidad la aprueba (y con eso se crean los pagos)
                .requestMatchers(HttpMethod.PATCH, "/api/planillas/*/aprobar")
                    .hasAnyRole("ADMIN", "CONTABILIDAD")
                .requestMatchers(HttpMethod.GET, "/api/planillas", "/api/planillas/**")
                    .hasAnyRole("ADMIN", "RRHH", "CONTABILIDAD")
                .requestMatchers("/api/planillas", "/api/planillas/**")
                    .hasAnyRole("ADMIN", "RRHH")

                .requestMatchers(
                    "/api/pagos", "/api/pagos/**",
                    "/api/conciliacion", "/api/conciliacion/**"
                ).hasAnyRole("ADMIN", "CONTABILIDAD")

                .requestMatchers("/api/contabilidad", "/api/contabilidad/**")
                    .hasAnyRole("ADMIN", "CONTABILIDAD")

                .requestMatchers("/api/**")
                    .hasRole("ADMIN")

                .anyRequest().authenticated()
            )

            .httpBasic(basic -> basic.authenticationEntryPoint(authenticationEntryPoint))
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(authenticationEntryPoint)
                .accessDeniedHandler(accessDeniedHandler));

        return http.build();
    }
}
