package desarrolloWeb.backend.config;

import desarrolloWeb.backend.entity.Rol;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.service.PortalService;
import desarrolloWeb.backend.service.RostroService;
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
import java.util.Base64;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/* Vacaciones según el D. Leg. 713, descanso médico con documento, almacén sin precios y verificación facial */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Correcciones: vacaciones, descanso médico, almacén y rostro")
class CorreccionesRrhhAlmacenTest {

    private static final LocalDate HOY = LocalDate.now(PortalService.ZONA);

    @Autowired private MockMvc mvc;
    @Autowired private TrabajadorRepository trabajadorRepository;
    @Autowired private UsuarioService usuarioService;
    @Autowired private RostroService rostroService;

    private Long nuevoId;
    private Long antiguoId;

    @BeforeEach
    void setUp() {
        Trabajador nuevo = new Trabajador(null, "Ana Nueva", "43456789", "Asistente", "Operaciones", "ACTIVO");
        nuevo.setFechaIngreso(HOY.minusMonths(3));
        nuevoId = trabajadorRepository.save(nuevo).getId();
        usuarioService.crearSiNoExiste("ana", "Trabaja123", Rol.TRABAJADOR, nuevoId);

        // Cumplió un año hace 11 meses: el plazo para gozar ese periodo vence en ~1 mes
        Trabajador antiguo = new Trabajador(null, "Luis Antiguo", "44567890", "Analista", "Contabilidad", "ACTIVO");
        antiguo.setFechaIngreso(HOY.minusYears(2).plusMonths(1));
        antiguoId = trabajadorRepository.save(antiguo).getId();
    }

    @Test
    @DisplayName("Vacaciones: sin un año de servicio no hay días; con el plazo por vencer RRHH recibe la alerta")
    void vacacionesSegunLey() throws Exception {
        String desde = HOY.plusDays(5).toString();
        mvc.perform(post("/api/mi/ausencias").with(httpBasic("ana", "Trabaja123")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"VACACIONES\",\"desde\":\"" + desde + "\",\"hasta\":\"" + desde + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("un año desde su ingreso")));

        mvc.perform(get("/api/ausencias/vacaciones/" + antiguoId).with(httpBasic("rrhh1", "Rrhh123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponibles").value(30))
                .andExpect(jsonPath("$.nivel").value("peligro"))
                .andExpect(jsonPath("$.periodos[0].estado").value("POR_VENCER"));
        mvc.perform(get("/api/notificaciones").with(httpBasic("rrhh1", "Rrhh123")))
                .andExpect(jsonPath("$[?(@.codigo == 'vac-vencidas')].cantidad").value(1));
    }

    @Test
    @DisplayName("Vacaciones: los bloques de menos de 7 días no pueden pasar de 15 en el periodo")
    void fraccionamiento() throws Exception {
        String cuerpo = "{\"trabajadorId\":" + antiguoId + ",\"tipo\":\"VACACIONES\",\"desde\":\"%s\",\"hasta\":\"%s\"}";
        LocalDate d = HOY.plusDays(2);
        for (int i = 0; i < 3; i++) {
            LocalDate ini = d.plusDays(i * 10L);
            mvc.perform(post("/api/ausencias").with(httpBasic("rrhh1", "Rrhh123")).contentType(MediaType.APPLICATION_JSON)
                            .content(cuerpo.formatted(ini, ini.plusDays(4))))
                    .andExpect(status().isCreated());
        }
        LocalDate cuarta = d.plusDays(40);
        mvc.perform(post("/api/ausencias").with(httpBasic("rrhh1", "Rrhh123")).contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo.formatted(cuarta, cuarta.plusDays(1))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("bloque de 7")));
    }

    @Test
    @DisplayName("Descanso médico: sin documento se rechaza; con PDF se guarda y RRHH lo descarga")
    void descansoMedico() throws Exception {
        String base = "{\"tipo\":\"DESCANSO_MEDICO\",\"desde\":\"" + HOY + "\",\"hasta\":\"" + HOY.plusDays(1) + "\"";
        mvc.perform(post("/api/mi/ausencias").with(httpBasic("ana", "Trabaja123")).contentType(MediaType.APPLICATION_JSON)
                        .content(base + "}"))
                .andExpect(status().isBadRequest());
        String pdf = Base64.getEncoder().encodeToString("%PDF-1.4 certificado".getBytes());
        String r = mvc.perform(post("/api/mi/ausencias").with(httpBasic("ana", "Trabaja123")).contentType(MediaType.APPLICATION_JSON)
                        .content(base + ",\"documento\":\"data:application/pdf;base64," + pdf + "\",\"documentoNombre\":\"citt.pdf\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentoNombre").value("citt.pdf"))
                .andReturn().getResponse().getContentAsString();
        String id = r.replaceAll("^\\{\"id\":(\\d+).*$", "$1");
        mvc.perform(get("/api/ausencias/" + id + "/documento").with(httpBasic("rrhh1", "Rrhh123")))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().contentType("application/pdf"));
        // Un archivo que no es PDF ni imagen se rechaza
        String txt = Base64.getEncoder().encodeToString("hola".getBytes());
        mvc.perform(post("/api/mi/ausencias").with(httpBasic("ana", "Trabaja123")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\":\"DESCANSO_MEDICO\",\"desde\":\"" + HOY.plusDays(10) + "\",\"hasta\":\"" + HOY.plusDays(10)
                                + "\",\"documento\":\"" + txt + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Almacén: ve la lista de despacho pero no las ventas ni los clientes")
    void almacenSinPrecios() throws Exception {
        var almacen = user("almacen.prueba").roles("ALMACEN");
        mvc.perform(get("/api/despachos").with(almacen)).andExpect(status().isOk());
        mvc.perform(get("/api/ventas").with(almacen)).andExpect(status().isForbidden());
        mvc.perform(get("/api/clientes").with(almacen)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Rostro: sin referencia aprobada la marcación queda pendiente; con el mismo rostro se verifica")
    void verificacionFacial() {
        List<Double> rostro = Collections.nCopies(128, 0.1);
        assertThat(rostroService.verificar(nuevoId, rostro).verificacion()).isEqualTo("PENDIENTE");

        var r = new desarrolloWeb.backend.entity.RostroTrabajador();
        r.setTrabajadorId(nuevoId);
        r.setFoto(new byte[]{1});
        r.setDescriptor(rostro.toString());
        r.setConsentimientoEn(java.time.LocalDateTime.now());
        r.setRegistradoEn(java.time.LocalDateTime.now());
        r.setEstado(desarrolloWeb.backend.entity.RostroTrabajador.Estado.APROBADO);
        rostroRepository.save(r);

        assertThat(rostroService.verificar(nuevoId, rostro).verificacion()).isEqualTo("VERIFICADA");
        assertThat(rostroService.verificar(nuevoId, Collections.nCopies(128, 0.3)).verificacion()).isEqualTo("PENDIENTE");
        assertThat(rostroService.verificar(nuevoId, null).motivo()).contains("No se detectó");
    }

    @Autowired private desarrolloWeb.backend.repository.RostroTrabajadorRepository rostroRepository;
}
