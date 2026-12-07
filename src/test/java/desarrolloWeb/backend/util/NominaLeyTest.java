package desarrolloWeb.backend.util;

import desarrolloWeb.backend.entity.DescuentoProgramado;
import desarrolloWeb.backend.service.DescuentoProgramadoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Nómina según ley: falta, sobretiempo, retenciones y beneficios")
class NominaLeyTest {

    private static final BigDecimal SUELDO = new BigDecimal("1800.00");

    @Test
    @DisplayName("Una falta descuenta el día y la parte del descanso semanal: sueldo × 7 / 180")
    void falta() {
        assertThat(CalculadoraPlanilla.descuentoFaltas(SUELDO, 1)).isEqualByComparingTo("70.00");
        assertThat(CalculadoraPlanilla.descuentoFaltas(SUELDO, 3)).isEqualByComparingTo("210.00");
    }

    @Test
    void descuentoPorFaltaRespetaLaJornadaSemanal() {
        assertThat(CalculadoraPlanilla.descuentoFaltas(SUELDO, 1, 5)).isEqualByComparingTo("72.00");
        assertThat(CalculadoraPlanilla.descuentoFaltas(SUELDO, 1, 6)).isEqualByComparingTo("70.00");
    }

    @Test
    @DisplayName("Sobretiempo: 25 % las 2 primeras horas del día y 35 % las siguientes")
    void sobretiempo() {
        // valor hora = 1800 / 240 = 7.50 → 25 %: 9.375 · 35 %: 10.125
        CalculadoraPlanilla.Sobretiempo s = CalculadoraPlanilla.sobretiempo(SUELDO,
                List.of(new BigDecimal("3"), new BigDecimal("1")));
        assertThat(s.horas()).isEqualByComparingTo("4");
        assertThat(s.pago25()).isEqualByComparingTo("28.13"); // 3 h × 9.375
        assertThat(s.pago35()).isEqualByComparingTo("10.13"); // 1 h × 10.125
    }

    @Test
    @DisplayName("El sobretiempo es remuneración: sube la base de la pensión")
    void sobretiempoRemunerativo() {
        CalculadoraPlanilla.Calculo c = CalculadoraPlanilla.calcular(SUELDO, 30, "ONP", null,
                CalculadoraPlanilla.Parametros.REFERENCIALES, BigDecimal.ZERO, new BigDecimal("100.00"));
        assertThat(c.remuneracionBruta()).isEqualByComparingTo("1900.00");
        assertThat(c.descuentoPension()).isEqualByComparingTo("247.00");
    }

    @Test
    @DisplayName("Retención por alimentos: porcentaje del neto con tope de 60 % para todas las judiciales")
    void retenciones() {
        DescuentoProgramado alimentos = descuento(1L, DescuentoProgramado.Tipo.RETENCION_ALIMENTOS, null, new BigDecimal("40"), null);
        DescuentoProgramado fija = descuento(2L, DescuentoProgramado.Tipo.RETENCION_JUDICIAL, new BigDecimal("500"), null, null);
        DescuentoProgramado adelanto = descuento(3L, DescuentoProgramado.Tipo.ADELANTO, new BigDecimal("300"), null, new BigDecimal("200"));
        var a = DescuentoProgramadoService.calcular(new BigDecimal("1000.00"), List.of(adelanto, fija, alimentos));
        // alimentos 400, la fija solo cabe hasta 600 (200), el adelanto toma su saldo (200) de lo que queda (400)
        assertThat(a.retencionJudicial()).isEqualByComparingTo("600.00");
        assertThat(a.adelantos()).isEqualByComparingTo("200.00");
        assertThat(a.aplicados()).hasSize(3);
    }

    @Test
    @DisplayName("Un adelanto no se descuenta antes de su primer mes ni cuando ya no tiene saldo")
    void vigencia() {
        DescuentoProgramado d = descuento(1L, DescuentoProgramado.Tipo.ADELANTO, new BigDecimal("100"), null, new BigDecimal("100"));
        d.setDesde(LocalDate.of(2026, 12, 1));
        assertThat(d.vigenteEn(YearMonth.of(2026, 11))).isFalse();
        assertThat(d.vigenteEn(YearMonth.of(2026, 12))).isTrue();
        d.setSaldo(BigDecimal.ZERO);
        assertThat(d.vigenteEn(YearMonth.of(2026, 12))).isFalse();
    }

    @Test
    @DisplayName("Gratificación: sueldo / 6 por mes completo y 9 % de bonificación")
    void gratificacion() {
        // Ingresó el 10 de marzo: abril, mayo y junio completos
        int meses = CalculadoraBeneficios.mesesCompletos(LocalDate.of(2026, 3, 10), null, YearMonth.of(2026, 1), YearMonth.of(2026, 6));
        assertThat(meses).isEqualTo(3);
        BigDecimal grati = CalculadoraBeneficios.gratificacion(SUELDO, meses);
        assertThat(grati).isEqualByComparingTo("900.00");
        assertThat(CalculadoraBeneficios.bonificacion(grati)).isEqualByComparingTo("81.00");
    }

    @Test
    void beneficiosMypeAplicanLosFactoresDelRegimenLaboral() {
        assertThat(CalculadoraBeneficios.gratificacion(SUELDO, 6, "MICROEMPRESA")).isEqualByComparingTo("0.00");
        assertThat(CalculadoraBeneficios.gratificacion(SUELDO, 6, "PEQUENA_EMPRESA")).isEqualByComparingTo("900.00");
        assertThat(CalculadoraBeneficios.cts(new BigDecimal("900.00"), "MICROEMPRESA")).isEqualByComparingTo("0.00");
        assertThat(CalculadoraBeneficios.cts(new BigDecimal("900.00"), "PEQUENA_EMPRESA")).isEqualByComparingTo("450.00");
    }

    @Test
    @DisplayName("CTS: (sueldo + 1/6 de gratificación) / 12 por mes y / 360 por día")
    void cts() {
        BigDecimal rc = CalculadoraBeneficios.remuneracionCts(SUELDO, SUELDO);
        assertThat(rc).isEqualByComparingTo("2100.00");
        CalculadoraBeneficios.Tiempo t = CalculadoraBeneficios.tiempo(LocalDate.of(2026, 6, 16), null,
                LocalDate.of(2026, 5, 1), LocalDate.of(2026, 10, 31));
        assertThat(t.meses()).isEqualTo(4);
        assertThat(t.dias()).isEqualTo(16);
        // 2100 × 4/12 + 2100 × 16/360 = 700 + 93.33
        assertThat(CalculadoraBeneficios.porTiempo(rc, t)).isEqualByComparingTo("793.33");
    }

    private static DescuentoProgramado descuento(Long id, DescuentoProgramado.Tipo tipo, BigDecimal cuota,
                                                 BigDecimal porcentaje, BigDecimal saldo) {
        DescuentoProgramado d = new DescuentoProgramado() {
            @Override
            public Long getId() { return id; }
        };
        d.setTipo(tipo);
        d.setCuota(cuota);
        d.setPorcentaje(porcentaje);
        d.setSaldo(saldo);
        d.setDesde(LocalDate.of(2026, 1, 1));
        return d;
    }
}
