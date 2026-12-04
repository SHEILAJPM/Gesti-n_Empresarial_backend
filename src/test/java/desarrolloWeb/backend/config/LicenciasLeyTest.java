package desarrolloWeb.backend.config;

import desarrolloWeb.backend.entity.Marcacion;
import desarrolloWeb.backend.entity.TipoMarcacion;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.repository.MarcacionRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.service.AsistenciaService;
import desarrolloWeb.backend.service.PortalService;
import desarrolloWeb.backend.util.CalculadoraAsistencia;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Base64;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/* Licencias de la ley peruana (maternidad, paternidad, familiar grave, lactancia) y aviso de abandono de trabajo */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Licencias de ley y abandono de trabajo")
class LicenciasLeyTest {

    private static final LocalDate HOY = LocalDate.now(PortalService.ZONA);
    private static final String PDF = "data:application/pdf;base64," + Base64.getEncoder().encodeToString("%PDF-1.4 partida".getBytes());

    @Autowired private MockMvc mvc;
    @Autowired private TrabajadorRepository trabajadorRepository;
    @Autowired private MarcacionRepository marcacionRepository;
    @Autowired private AsistenciaService asistenciaService;

    private Long trabajadorId;

    @BeforeEach
    void setUp() {
        Trabajador t = new Trabajador(null, "Luis Padre", "47778889", "Analista", "Contabilidad", "ACTIVO");
        t.setFechaIngreso(HOY.minusYears(1));
        trabajadorId = trabajadorRepository.save(t).getId();
    }

    private org.springframework.test.web.servlet.ResultActions registrar(String tipo, LocalDate desde, LocalDate hasta, boolean conDocumento)
            throws Exception {
        return mvc.perform(post("/api/ausencias").with(httpBasic("rrhh1", "Rrhh123")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"trabajadorId\":" + trabajadorId + ",\"tipo\":\"" + tipo + "\",\"desde\":\"" + desde + "\",\"hasta\":\"" + hasta + "\""
                        + (conDocumento ? ",\"documento\":\"" + PDF + "\",\"documentoNombre\":\"sustento.pdf\"" : "") + "}"));
    }

    @Test
    @DisplayName("Paternidad: exige la partida de nacimiento y no pasa de 30 días")
    void paternidad() throws Exception {
        LocalDate d = HOY.plusDays(3);
        registrar("PATERNIDAD", d, d.plusDays(9), false).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("partida de nacimiento")));
        registrar("PATERNIDAD", d, d.plusDays(30), true).andExpect(status().isBadRequest());
        registrar("PATERNIDAD", d, d.plusDays(9), true).andExpect(status().isCreated())
                .andExpect(jsonPath("$.conGoce").value(true));
    }

    @Test
    @DisplayName("Familiar grave: hasta 7 días en el año")
    void familiarGrave() throws Exception {
        LocalDate d = HOY.plusDays(2);
        registrar("FAMILIAR_GRAVE", d, d.plusDays(4), true).andExpect(status().isCreated());
        registrar("FAMILIAR_GRAVE", d.plusDays(20), d.plusDays(22), true).andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("7 días al año")));
    }

    @Test
    @DisplayName("Maternidad: 98 días con subsidio EsSalud")
    void maternidad() throws Exception {
        LocalDate d = HOY.plusDays(5);
        registrar("MATERNIDAD", d, d.plusDays(97), true).andExpect(status().isCreated())
                .andExpect(jsonPath("$.dias").value(98))
                .andExpect(jsonPath("$.subsidioEssalud").value(true));
    }

    @Test
    @DisplayName("Lactancia: no choca con otras ausencias y corre una hora la entrada sin contar tardanza")
    void lactancia() throws Exception {
        LocalDate d = HOY.plusDays(1);
        registrar("LACTANCIA", d, d.plusDays(200), true).andExpect(status().isCreated());
        registrar("PERMISO_CON_GOCE", d.plusDays(10), d.plusDays(10), false).andExpect(status().isCreated());

        // 08:40 con entrada 08:00 y 10 min de tolerancia: tardanza normal, pero no con hora de lactancia
        LocalDate dia = LocalDate.of(2026, 3, 2);
        Marcacion m = new Marcacion();
        m.setTipo(TipoMarcacion.ENTRADA);
        m.setFechaHora(dia.atTime(8, 40));
        YearMonth mar = YearMonth.of(2026, 3);
        var sin = CalculadoraAsistencia.calcular(List.of(m), mar, dia, dia, dia.plusDays(1), LocalTime.of(8, 0), 10, Set.of(), Set.of());
        var con = CalculadoraAsistencia.calcular(List.of(m), mar, dia, dia, dia.plusDays(1), LocalTime.of(8, 0), 10, Set.of(), Set.of(dia));
        assertThat(sin.tardanzas()).isEqualTo(1);
        assertThat(con.tardanzas()).isZero();
    }

    @Test
    @DisplayName("Abandono: más de 3 días laborables seguidos sin marcar ni justificar genera el aviso")
    void abandono() {
        // Marcó hace 20 días y desde entonces nada: muchas faltas seguidas
        LocalDate dia = HOY.minusDays(20);
        while (dia.getDayOfWeek() == DayOfWeek.SATURDAY || dia.getDayOfWeek() == DayOfWeek.SUNDAY) dia = dia.minusDays(1);
        Marcacion m = new Marcacion();
        m.setTrabajadorId(trabajadorId);
        m.setTipo(TipoMarcacion.ENTRADA);
        m.setFechaHora(dia.atTime(8, 0));
        marcacionRepository.save(m);
        assertThat(asistenciaService.posiblesAbandonos())
                .anySatisfy(a -> {
                    assertThat(a.trabajadorId()).isEqualTo(trabajadorId);
                    assertThat(a.causal()).contains("seguidos");
                });
    }
}
