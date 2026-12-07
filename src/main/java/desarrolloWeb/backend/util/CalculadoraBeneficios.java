package desarrolloWeb.backend.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;
import java.time.YearMonth;

/* Beneficios sociales del régimen general (Perú):
   - Gratificaciones (Ley 27735, D.S. 005-2002-TR): una remuneración en julio (semestre enero-junio) y otra en
     diciembre (julio-diciembre), proporcional a los meses calendario completos trabajados (sueldo / 6 por mes).
     No pagan pensión ni EsSalud; en su lugar el trabajador recibe la bonificación extraordinaria del 9 %
     (Ley 30334, lo que habría sido el aporte a EsSalud).
   - CTS (D. Leg. 650, D.S. 001-97-TR): se deposita en mayo (periodo noviembre-abril) y en noviembre (mayo-octubre).
     Remuneración computable = sueldo + 1/6 de la gratificación del semestre; se paga 1/12 por mes completo y
     1/360 por día.
   - Al cese (liquidación): vacaciones no gozadas, vacaciones truncas (1/12 por mes, 1/360 por día), gratificación
     trunca y CTS trunca. */
public final class CalculadoraBeneficios {

    public static final BigDecimal BONIFICACION_EXTRAORDINARIA = new BigDecimal("0.09");

    private CalculadoraBeneficios() {
    }

    /* Tiempo de servicio de un rango: meses completos y días sueltos */
    public record Tiempo(int meses, int dias) {
        public boolean vacio() { return meses == 0 && dias == 0; }
    }

    /* Semestre de la gratificación: julio → enero a junio; diciembre → julio a diciembre */
    public static YearMonth[] semestreGratificacion(int anio, int mes) {
        if (mes == 7) return new YearMonth[]{YearMonth.of(anio, 1), YearMonth.of(anio, 6)};
        if (mes == 12) return new YearMonth[]{YearMonth.of(anio, 7), YearMonth.of(anio, 12)};
        throw new IllegalArgumentException("La gratificación se paga en julio (7) o diciembre (12)");
    }

    /* Periodo de la CTS: mayo → noviembre del año anterior a abril; noviembre → mayo a octubre */
    public static LocalDate[] periodoCts(int anio, int mes) {
        if (mes == 5) return new LocalDate[]{LocalDate.of(anio - 1, 11, 1), LocalDate.of(anio, 4, 30)};
        if (mes == 11) return new LocalDate[]{LocalDate.of(anio, 5, 1), LocalDate.of(anio, 10, 31)};
        throw new IllegalArgumentException("La CTS se deposita en mayo (5) o noviembre (11)");
    }

    /* Meses calendario completos trabajados entre dos meses (incluidos) */
    public static int mesesCompletos(LocalDate ingreso, LocalDate cese, YearMonth desde, YearMonth hasta) {
        int meses = 0;
        for (YearMonth m = desde; !m.isAfter(hasta); m = m.plusMonths(1)) {
            boolean desdeElInicio = ingreso != null && !ingreso.isAfter(m.atDay(1));
            boolean hastaElFinal = cese == null || !cese.isBefore(m.atEndOfMonth());
            if (desdeElInicio && hastaElFinal) meses++;
        }
        return meses;
    }

    /* Meses y días entre dos fechas (ambas incluidas), recortadas al ingreso y al cese */
    public static Tiempo tiempo(LocalDate ingreso, LocalDate cese, LocalDate desde, LocalDate hasta) {
        LocalDate inicio = ingreso != null && ingreso.isAfter(desde) ? ingreso : desde;
        LocalDate fin = cese != null && cese.isBefore(hasta) ? cese : hasta;
        if (ingreso == null || fin.isBefore(inicio)) return new Tiempo(0, 0);
        Period p = Period.between(inicio, fin.plusDays(1));
        return new Tiempo(p.getYears() * 12 + p.getMonths(), p.getDays());
    }

    public static BigDecimal gratificacion(BigDecimal sueldo, int meses) {
        return sueldo.multiply(BigDecimal.valueOf(Math.min(6, meses))).divide(BigDecimal.valueOf(6), 2, RoundingMode.HALF_UP);
    }

    /** Beneficio legal según inscripción del trabajador en el régimen laboral MYPE. */
    public static BigDecimal gratificacion(BigDecimal sueldo, int meses, String regimenLaboral) {
        BigDecimal factor = "MICROEMPRESA".equals(regimenLaboral) ? BigDecimal.ZERO
                : "PEQUENA_EMPRESA".equals(regimenLaboral) ? new BigDecimal("0.5") : BigDecimal.ONE;
        return gratificacion(sueldo, meses).multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal bonificacion(BigDecimal gratificacion) {
        return gratificacion.multiply(BONIFICACION_EXTRAORDINARIA).setScale(2, RoundingMode.HALF_UP);
    }

    /* Remuneración computable de la CTS: sueldo + 1/6 de la gratificación */
    public static BigDecimal remuneracionCts(BigDecimal sueldo, BigDecimal gratificacion) {
        return sueldo.add(gratificacion.divide(BigDecimal.valueOf(6), 2, RoundingMode.HALF_UP));
    }

    public static BigDecimal cts(BigDecimal montoGeneral, String regimenLaboral) {
        BigDecimal factor = "MICROEMPRESA".equals(regimenLaboral) ? BigDecimal.ZERO
                : "PEQUENA_EMPRESA".equals(regimenLaboral) ? new BigDecimal("0.5") : BigDecimal.ONE;
        return montoGeneral.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }

    /* 1/12 por mes y 1/360 por día de una remuneración (CTS y vacaciones truncas) */
    public static BigDecimal porTiempo(BigDecimal remuneracion, Tiempo t) {
        BigDecimal meses = remuneracion.multiply(BigDecimal.valueOf(t.meses())).divide(BigDecimal.valueOf(12), 4, RoundingMode.HALF_UP);
        BigDecimal dias = remuneracion.multiply(BigDecimal.valueOf(t.dias())).divide(BigDecimal.valueOf(360), 4, RoundingMode.HALF_UP);
        return meses.add(dias).setScale(2, RoundingMode.HALF_UP);
    }
}
