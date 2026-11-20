package desarrolloWeb.backend.util;

import desarrolloWeb.backend.entity.Ausencia;
import desarrolloWeb.backend.service.AusenciaService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Planilla con asistencia: faltas, días sin goce y tardanzas")
class DescuentosAsistenciaTest {

    private static final YearMonth OCT = YearMonth.of(2026, 10);

    @Test
    @DisplayName("Una falta descuenta sueldo / 30 y cada minuto de tardanza sueldo / 30 / 8 / 60")
    void tarifas() {
        assertThat(CalculadoraPlanilla.descuentoDias(new BigDecimal("1800.00"), 1)).isEqualByComparingTo("60.00");
        assertThat(CalculadoraPlanilla.descuentoTardanza(new BigDecimal("1800.00"), 65)).isEqualByComparingTo("8.13");
    }

    @Test
    @DisplayName("El descuento baja la remuneración y con ella la pensión")
    void baseMenor() {
        CalculadoraPlanilla.Calculo sin = CalculadoraPlanilla.calcular(new BigDecimal("1800.00"), 30, "ONP", null);
        CalculadoraPlanilla.Calculo con = CalculadoraPlanilla.calcular(new BigDecimal("1800.00"), 30, "ONP", null,
                CalculadoraPlanilla.Parametros.REFERENCIALES, new BigDecimal("68.13"));
        assertThat(con.remuneracionBruta()).isEqualByComparingTo("1731.87");
        assertThat(con.descuentoPension()).isLessThan(sin.descuentoPension());
    }

    @Test
    @DisplayName("Un día con ausencia aprobada no es falta")
    void justificados() {
        CalculadoraAsistencia.Resultado r = CalculadoraAsistencia.calcular(List.of(), OCT, LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 10, 2), LocalDate.of(2026, 11, 16), LocalTime.of(8, 0), 10,
                Set.of(LocalDate.of(2026, 10, 1)));
        assertThat(r.faltas()).isEqualTo(1);
        assertThat(r.diasJustificados()).isEqualTo(1);
    }

    @Test
    @DisplayName("Los días sin goce cuentan solo de lunes a viernes y dentro del mes")
    void diasSinGoce() {
        Ausencia sinGoce = ausencia(Ausencia.Tipo.PERMISO_SIN_GOCE, LocalDate.of(2026, 10, 30), LocalDate.of(2026, 11, 3));
        Ausencia conGoce = ausencia(Ausencia.Tipo.VACACIONES, LocalDate.of(2026, 10, 5), LocalDate.of(2026, 10, 9));
        // 30/10 (viernes) cuenta; 31/10 es sábado; noviembre no es de este mes; las vacaciones se pagan
        assertThat(AusenciaService.diasSinGoce(List.of(sinGoce, conGoce), OCT, OCT.atDay(1), OCT.atEndOfMonth())).isEqualTo(1);
    }

    private static Ausencia ausencia(Ausencia.Tipo tipo, LocalDate desde, LocalDate hasta) {
        Ausencia a = new Ausencia();
        a.setTipo(tipo);
        a.setDesde(desde);
        a.setHasta(hasta);
        return a;
    }
}
