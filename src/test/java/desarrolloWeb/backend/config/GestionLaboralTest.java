package desarrolloWeb.backend.config;

import desarrolloWeb.backend.entity.Marcacion;
import desarrolloWeb.backend.entity.TipoMarcacion;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.repository.DescuentoProgramadoRepository;
import desarrolloWeb.backend.repository.MarcacionRepository;
import desarrolloWeb.backend.repository.TrabajadorRepository;
import desarrolloWeb.backend.service.PortalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/* Sobretiempo, descuentos programados y reducción de vacaciones llegan a la planilla */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Gestión laboral en la planilla")
class GestionLaboralTest {

    private static final LocalDate HOY = LocalDate.now(PortalService.ZONA);
    private static final YearMonth MES = YearMonth.from(HOY).minusMonths(1);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired private MockMvc mvc;
    @Autowired private TrabajadorRepository trabajadorRepository;
    @Autowired private MarcacionRepository marcacionRepository;
    @Autowired private DescuentoProgramadoRepository descuentoRepository;

    private Long id;
    private LocalDate trabajado;

    @BeforeEach
    void setUp() {
        Trabajador t = new Trabajador(null, "Marta Quispe", "48889990", "Asistente", "Ventas", "ACTIVO");
        t.setFechaIngreso(HOY.minusYears(2).minusMonths(2));
        t.setSueldo(new BigDecimal("1800.00"));
        t.setSistemaPension("ONP");
        id = trabajadorRepository.save(t).getId();
        trabajado = MES.atDay(10);
        while (trabajado.getDayOfWeek() == DayOfWeek.SATURDAY || trabajado.getDayOfWeek() == DayOfWeek.SUNDAY) {
            trabajado = trabajado.plusDays(1);
        }
        Marcacion m = new Marcacion();
        m.setTrabajadorId(id);
        m.setTipo(TipoMarcacion.ENTRADA);
        m.setFechaHora(trabajado.atTime(8, 0));
        marcacionRepository.save(m);
    }

    private ResultActions rrhh(String url, String cuerpo) throws Exception {
        return mvc.perform(post(url).with(httpBasic("rrhh1", "Rrhh123")).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    @Test
    @DisplayName("Sobretiempo: solo en días trabajados y una vez por día")
    void sobretiempo() throws Exception {
        rrhh("/api/sobretiempos", "{\"trabajadorId\":" + id + ",\"fecha\":\"" + trabajado + "\",\"horas\":3}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.importe").value(28.88));
        rrhh("/api/sobretiempos", "{\"trabajadorId\":" + id + ",\"fecha\":\"" + trabajado + "\",\"horas\":1}")
                .andExpect(status().isConflict());
        rrhh("/api/sobretiempos", "{\"trabajadorId\":" + id + ",\"fecha\":\"" + trabajado.plusDays(1) + "\",\"horas\":1}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("no marcó asistencia")));
    }

    @Test
    @DisplayName("Retención por alimentos: no más de 60 %")
    void tope() throws Exception {
        rrhh("/api/descuentos-programados", "{\"trabajadorId\":" + id + ",\"tipo\":\"RETENCION_ALIMENTOS\",\"porcentaje\":70,"
                + "\"desde\":\"" + MES.atDay(1) + "\",\"referencia\":\"Exp. 123-2026\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Reducción de vacaciones: hasta 15 días por periodo")
    void reduccion() throws Exception {
        LocalDate periodo = HOY.minusYears(2).minusMonths(2).plusYears(1);
        rrhh("/api/acuerdos-vacacionales", "{\"trabajadorId\":" + id + ",\"periodoDesde\":\"" + periodo + "\",\"dias\":10,"
                + "\"referencia\":\"Acuerdo 01\",\"fechaPago\":\"" + MES.atDay(28) + "\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.compensacion").value(600.0));
        rrhh("/api/acuerdos-vacacionales", "{\"trabajadorId\":" + id + ",\"periodoDesde\":\"" + periodo + "\",\"dias\":6,"
                + "\"referencia\":\"Acuerdo 02\",\"fechaPago\":\"" + MES.atDay(28) + "\"}")
                .andExpect(status().isConflict());
        mvc.perform(get("/api/ausencias/vacaciones/" + id).with(httpBasic("rrhh1", "Rrhh123")))
                .andExpect(jsonPath("$.periodos[1].reducidos").value(10));
    }

    @Test
    @DisplayName("La planilla suma sobretiempo y compensación, descuenta el adelanto y al aprobar baja su saldo")
    void planilla() throws Exception {
        rrhh("/api/sobretiempos", "{\"trabajadorId\":" + id + ",\"fecha\":\"" + trabajado + "\",\"horas\":3}")
                .andExpect(status().isCreated());
        rrhh("/api/descuentos-programados", "{\"trabajadorId\":" + id + ",\"tipo\":\"ADELANTO\",\"cuota\":100,\"saldo\":150,"
                + "\"desde\":\"" + MES.atDay(1) + "\",\"referencia\":\"Solicitud firmada\"}")
                .andExpect(status().isCreated());
        rrhh("/api/acuerdos-vacacionales", "{\"trabajadorId\":" + id + ",\"periodoDesde\":\""
                + HOY.minusYears(2).minusMonths(2).plusYears(1) + "\",\"dias\":10,\"referencia\":\"Acuerdo 01\",\"fechaPago\":\""
                + MES.atDay(28) + "\"}").andExpect(status().isCreated());

        String generada = rrhh("/api/planillas/generar", "{\"anio\":" + MES.getYear() + ",\"mes\":" + MES.getMonthValue()
                + ",\"descontarAsistencia\":false}").andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode planilla = JSON.readTree(generada);
        JsonNode d = null;
        for (JsonNode x : planilla.get("detalles")) if (x.get("trabajadorId").asLong() == id) d = x;
        assertThat(d).isNotNull();
        assertThat(d.get("pagoSobretiempo").decimalValue()).isEqualByComparingTo("28.88");
        assertThat(d.get("compensacionVacacional").decimalValue()).isEqualByComparingTo("600.00");
        assertThat(d.get("remuneracionBruta").decimalValue()).isEqualByComparingTo("2428.88");
        assertThat(d.get("descuentoAdelantos").decimalValue()).isEqualByComparingTo("100.00");
        assertThat(d.get("neto").decimalValue()).isEqualByComparingTo(d.get("netoLegal").decimalValue().subtract(new BigDecimal("100")));

        mvc.perform(patch("/api/planillas/" + planilla.get("id").asLong() + "/aprobar").with(httpBasic("contabilidad1", "Conta123"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"fechaPago\":\"" + HOY + "\"}")).andExpect(status().isOk());
        assertThat(descuentoRepository.findAll()).singleElement()
                .satisfies(x -> assertThat(x.getSaldo()).isEqualByComparingTo("50.00"));
    }

    @Test
    @DisplayName("Liquidación: vacaciones, gratificación y CTS truncas; Contabilidad la paga una sola vez")
    void liquidacion() throws Exception {
        mvc.perform(get("/api/beneficios/liquidacion/" + id).with(httpBasic("rrhh1", "Rrhh123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conceptos[?(@.concepto == 'CTS trunca')]").exists());
        mvc.perform(post("/api/beneficios/liquidacion/" + id + "/pagar").with(httpBasic("rrhh1", "Rrhh123"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"fechaPago\":\"" + HOY + "\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/beneficios/liquidacion/" + id + "/pagar").with(httpBasic("contabilidad1", "Conta123"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"fechaPago\":\"" + HOY + "\"}"))
                .andExpect(status().isConflict());
    }
}
