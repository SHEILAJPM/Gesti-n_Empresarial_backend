package desarrolloWeb.backend.config;

import desarrolloWeb.backend.entity.Rol;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.repository.BitacoraRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/* Tareas, ausencias, avisos, bitácora y "olvidé mi contraseña": permisos y flujo de punta a punta */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Tareas, ausencias, avisos y bitácora")
class NuevosModulosTest {

    private static final LocalDate HOY = LocalDate.now(desarrolloWeb.backend.service.PortalService.ZONA);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private TrabajadorRepository trabajadorRepository;
    @Autowired
    private UsuarioService usuarioService;
    @Autowired
    private BitacoraRepository bitacoraRepository;

    private Long trabajadorId;

    @BeforeEach
    void setUp() {
        Trabajador t = new Trabajador(null, "Ana Flores", "43456789", "Asistente", "Operaciones", "ACTIVO");
        t.setFechaIngreso(LocalDate.of(2025, 1, 10));
        trabajadorId = trabajadorRepository.save(t).getId();
        usuarioService.crearSiNoExiste("ana", "Trabaja123", Rol.TRABAJADOR, trabajadorId);
    }

    @Test
    @DisplayName("Las áreas asignan tareas; el personal no")
    void permisosTareas() throws Exception {
        mockMvc.perform(get("/api/tareas").with(httpBasic("contabilidad1", "Conta123"))).andExpect(status().isOk());
        mockMvc.perform(get("/api/tareas").with(httpBasic("administracion1", "AdminArea123"))).andExpect(status().isOk());
        mockMvc.perform(get("/api/tareas").with(httpBasic("ana", "Trabaja123"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("RRHH asigna una tarea y el trabajador la termina desde Mi espacio")
    void flujoTarea() throws Exception {
        String cuerpo = "{\"titulo\":\"Archivar boletas\",\"trabajadorId\":" + trabajadorId + ",\"prioridad\":\"ALTA\"}";
        String respuesta = mockMvc.perform(post("/api/tareas").with(httpBasic("rrhh1", "Rrhh123"))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.creadaPor").value("rrhh1"))
                .andReturn().getResponse().getContentAsString();
        String id = respuesta.replaceAll("^\\{\"id\":(\\d+).*$", "$1");

        mockMvc.perform(get("/api/mi/tareas").with(httpBasic("ana", "Trabaja123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].titulo").value("Archivar boletas"));
        mockMvc.perform(get("/api/notificaciones").with(httpBasic("ana", "Trabaja123")))
                .andExpect(jsonPath("$[?(@.codigo == 'mis-tareas')].cantidad").value(1));

        mockMvc.perform(patch("/api/mi/tareas/" + id + "/estado").with(httpBasic("ana", "Trabaja123"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"HECHA\",\"comentario\":\"Listo\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("HECHA"))
                .andExpect(jsonPath("$.completadaEn").exists());

        // Una tarea terminada ya no se puede volver a mover
        mockMvc.perform(patch("/api/mi/tareas/" + id + "/estado").with(httpBasic("ana", "Trabaja123"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"EN_PROCESO\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("El trabajador pide un permiso, RRHH lo aprueba; Contabilidad no ve las ausencias")
    void flujoAusencia() throws Exception {
        String desde = HOY.plusDays(10).toString();
        String respuesta = mockMvc.perform(post("/api/mi/ausencias").with(httpBasic("ana", "Trabaja123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"PERMISO_SIN_GOCE\",\"desde\":\"" + desde + "\",\"hasta\":\"" + desde + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("PENDIENTE"))
                .andExpect(jsonPath("$.conGoce").value(false))
                .andReturn().getResponse().getContentAsString();
        String id = respuesta.replaceAll("^\\{\"id\":(\\d+).*$", "$1");

        // El mismo día otra vez: se cruza
        mockMvc.perform(post("/api/mi/ausencias").with(httpBasic("ana", "Trabaja123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"VACACIONES\",\"desde\":\"" + desde + "\",\"hasta\":\"" + desde + "\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/ausencias").with(httpBasic("contabilidad1", "Conta123"))).andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/ausencias/" + id + "/resolver").with(httpBasic("rrhh1", "Rrhh123"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"aprobar\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("APROBADA"))
                .andExpect(jsonPath("$.resueltaPor").value("rrhh1"));
    }

    @Test
    @DisplayName("La bitácora registra quién hizo el cambio y solo la ve el administrador")
    void bitacora() throws Exception {
        long antes = bitacoraRepository.count();
        mockMvc.perform(post("/api/tareas").with(httpBasic("rrhh1", "Rrhh123")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"titulo\":\"Revisar legajos\",\"trabajadorId\":" + trabajadorId + "}"));
        assertThat(bitacoraRepository.count()).isEqualTo(antes + 1);
        assertThat(bitacoraRepository.findAll()).anySatisfy(r -> {
            assertThat(r.getUsuario()).isEqualTo("rrhh1");
            assertThat(r.getRuta()).isEqualTo("/api/tareas");
            assertThat(r.getEstadoHttp()).isEqualTo(201);
        });

        String hoy = HOY.toString();
        mockMvc.perform(get("/api/bitacora?desde=" + hoy + "&hasta=" + hoy).with(httpBasic("rrhh1", "Rrhh123")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/bitacora?desde=" + hoy + "&hasta=" + hoy).with(httpBasic("admin", "Admin123")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("«Olvidé mi contraseña» es público, no revela si la cuenta existe y le llega al administrador")
    void olvideClave() throws Exception {
        mockMvc.perform(post("/api/auth/olvide-clave").contentType(MediaType.APPLICATION_JSON).content("{\"usuario\":\"ana\"}"))
                .andExpect(status().isAccepted());
        mockMvc.perform(post("/api/auth/olvide-clave").contentType(MediaType.APPLICATION_JSON).content("{\"usuario\":\"nadie\"}"))
                .andExpect(status().isAccepted());
        mockMvc.perform(get("/api/usuarios/solicitudes-clave").with(httpBasic("admin", "Admin123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].usuario").value("ana"));
    }

    @Test
    @DisplayName("Los reportes por vendedor y producto son de las áreas, no del personal")
    void reportesVentas() throws Exception {
        String url = "/api/ventas/reportes/por-vendedor?desde=2026-01-01&hasta=2026-12-31";
        mockMvc.perform(get(url).with(httpBasic("administracion1", "AdminArea123"))).andExpect(status().isOk());
        usuarioService.crearSiNoExiste("vende", "Vende1234", Rol.VENDEDOR, trabajadorRepository.save(
                new Trabajador(null, "Rosa Quispe", "41234567", "Vendedora", "Comercial", "ACTIVO")).getId());
        mockMvc.perform(get(url).with(httpBasic("vende", "Vende1234"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/ventas/por-despachar").with(httpBasic("vende", "Vende1234"))).andExpect(status().isOk());
    }
}
