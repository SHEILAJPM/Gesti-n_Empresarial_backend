package desarrolloWeb.backend.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;

/* Cálculo de la planilla mensual (régimen general, Perú).
   Tasas referenciales: la SBS publica las comisiones de AFP y pueden cambiar; actualizar aquí cuando ocurra.
   UIT, remuneración mínima y remuneración máxima asegurable llegan en Parametros (application.properties). */
public final class CalculadoraPlanilla {

    public static final BigDecimal TASA_ONP = new BigDecimal("0.1300"); // legacy PLE constant
    public static final BigDecimal APORTE_AFP = new BigDecimal("0.1000"); // legacy PLE constant
    public static final BigDecimal PRIMA_SEGURO_AFP = new BigDecimal("0.0137"); // legacy PLE constant
    public static final BigDecimal TASA_ESSALUD = new BigDecimal("0.0900"); // legacy default
    private static final Map<String, BigDecimal> COMISION_AFP_REFERENCIAL = Map.of(
            "Habitat", new BigDecimal("0.0147"), "Integra", new BigDecimal("0.0155"),
            "Prima", new BigDecimal("0.0160"), "Profuturo", new BigDecimal("0.0169"));

    /* El mes laboral se cuenta como 30 días */
    public static final int DIAS_MES = 30;

    /* Renta de 5ta: 7 UIT de deducción y escala progresiva acumulativa (límite del tramo en UIT → tasa) */
    static final BigDecimal DEDUCCION_UIT = new BigDecimal("7");
    private static final BigDecimal[][] TRAMOS_RENTA = {
            {new BigDecimal("5"), new BigDecimal("0.08")},
            {new BigDecimal("20"), new BigDecimal("0.14")},
            {new BigDecimal("35"), new BigDecimal("0.17")},
            {new BigDecimal("45"), new BigDecimal("0.20")},
            {null, new BigDecimal("0.30")}};
    /* Gratificaciones ordinarias de julio y diciembre: entran en la proyección anual */
    private static final int GRATIFICACIONES_ANUALES = 2;

    private CalculadoraPlanilla() {
    }

    /* uit: Unidad Impositiva Tributaria del año · rmv: remuneración mínima vital (base mínima de EsSalud)
       · rma: remuneración máxima asegurable de la SBS (tope de la prima de seguro AFP, cambia cada trimestre) */
    public record Parametros(BigDecimal uit, BigDecimal rmv, BigDecimal rma, BigDecimal tasaOnp,
                             BigDecimal aporteAfp, BigDecimal primaAfp, BigDecimal tasaEssalud,
                             BigDecimal asignacionFamiliar, Map<String, BigDecimal> comisionesFlujo,
                             Map<String, BigDecimal> comisionesSaldo) {
        public Parametros(BigDecimal uit, BigDecimal rmv, BigDecimal rma) {
            this(uit, rmv, rma, TASA_ONP, APORTE_AFP, PRIMA_SEGURO_AFP, TASA_ESSALUD,
                    new BigDecimal("0.1000"), COMISION_AFP_REFERENCIAL,
                    Map.of("Habitat", new BigDecimal("0.0125"), "Integra", new BigDecimal("0.0078"),
                            "Prima", new BigDecimal("0.0125"), "Profuturo", new BigDecimal("0.0068")));
        }

        public static final Parametros REFERENCIALES =
                new Parametros(new BigDecimal("5500.00"), new BigDecimal("1130.00"), new BigDecimal("12234.34"));
    }

    public record Calculo(int diasLaborados, BigDecimal remuneracionBruta, BigDecimal tasaPension,
                          BigDecimal descuentoPension, BigDecimal essalud, BigDecimal rentaQuinta, BigDecimal neto) {

        /* Mismo cálculo con la retención de 5ta descontada del neto */
        public Calculo conRentaQuinta(BigDecimal renta) {
            return new Calculo(diasLaborados, remuneracionBruta, tasaPension, descuentoPension, essalud, renta,
                    remuneracionBruta.subtract(descuentoPension).subtract(renta));
        }
    }

    /* Horas de la jornada para valorizar la tardanza: un minuto vale sueldo / 30 / 8 / 60 */
    public static final int HORAS_JORNADA = 8;

    /* Días no pagados de un permiso sin goce (y compensación por día de vacaciones reducido): sueldo / 30 por día */
    public static BigDecimal descuentoDias(BigDecimal sueldo, int dias) {
        return sueldo.multiply(BigDecimal.valueOf(dias))
                .divide(BigDecimal.valueOf(DIAS_MES), 2, RoundingMode.HALF_UP);
    }

    /* Falta injustificada: se pierde el día y la parte proporcional del descanso semanal remunerado
       (1/6 del domingo por cada día de la semana): sueldo / 30 × 7/6 = sueldo × 7 / 180 por falta */
    public static BigDecimal descuentoFaltas(BigDecimal sueldo, int faltas) {
        return descuentoFaltas(sueldo, faltas, 6);
    }

    public static BigDecimal descuentoFaltas(BigDecimal sueldo, int faltas, int diasPorSemana) {
        if (diasPorSemana != 5 && diasPorSemana != 6) {
            throw new IllegalArgumentException("La jornada semanal debe ser de 5 o 6 días");
        }
        BigDecimal factor = BigDecimal.ONE.add(BigDecimal.ONE.divide(BigDecimal.valueOf(diasPorSemana), 8, RoundingMode.HALF_UP));
        return sueldo.multiply(factor).multiply(BigDecimal.valueOf(faltas))
                .divide(BigDecimal.valueOf(DIAS_MES), 2, RoundingMode.HALF_UP);
    }

    /* Horas extra del mes (D.S. 007-2002-TR): valor hora = sueldo / 30 / 8.
       Cada día, las 2 primeras horas se pagan con 25 % adicional y las siguientes con 35 %. */
    public record Sobretiempo(BigDecimal horas, BigDecimal pago25, BigDecimal pago35) {
        public BigDecimal total() { return pago25.add(pago35); }
    }

    public static final BigDecimal RECARGO_25 = new BigDecimal("1.25");
    public static final BigDecimal RECARGO_35 = new BigDecimal("1.35");

    public static Sobretiempo sobretiempo(BigDecimal sueldo, java.util.List<BigDecimal> horasPorDia) {
        BigDecimal valorHora = sueldo.divide(BigDecimal.valueOf((long) DIAS_MES * HORAS_JORNADA), 6, RoundingMode.HALF_UP);
        BigDecimal dos = BigDecimal.valueOf(2);
        BigDecimal h25 = BigDecimal.ZERO;
        BigDecimal h35 = BigDecimal.ZERO;
        for (BigDecimal h : horasPorDia) {
            h25 = h25.add(h.min(dos));
            h35 = h35.add(h.subtract(dos).max(BigDecimal.ZERO));
        }
        return new Sobretiempo(h25.add(h35).setScale(2, RoundingMode.HALF_UP),
                valorHora.multiply(RECARGO_25).multiply(h25).setScale(2, RoundingMode.HALF_UP),
                valorHora.multiply(RECARGO_35).multiply(h35).setScale(2, RoundingMode.HALF_UP));
    }

    /* Descuento por minutos de tardanza */
    public static BigDecimal descuentoTardanza(BigDecimal sueldo, int minutos) {
        return sueldo.multiply(BigDecimal.valueOf(minutos))
                .divide(BigDecimal.valueOf((long) DIAS_MES * HORAS_JORNADA * 60), 2, RoundingMode.HALF_UP);
    }

    /* Días trabajados en el periodo según ingreso y cese; 0 si no estuvo en planilla ese mes */
    public static int diasLaborados(LocalDate ingreso, LocalDate cese, YearMonth periodo) {
        LocalDate inicio = periodo.atDay(1);
        LocalDate fin = periodo.atEndOfMonth();
        if (ingreso == null || ingreso.isAfter(fin) || (cese != null && cese.isBefore(inicio))) {
            return 0;
        }
        boolean mesCompleto = !ingreso.isAfter(inicio) && (cese == null || !cese.isBefore(fin));
        if (mesCompleto) {
            return DIAS_MES;
        }
        LocalDate desde = ingreso.isAfter(inicio) ? ingreso : inicio;
        LocalDate hasta = cese != null && cese.isBefore(fin) ? cese : fin;
        int dias = (int) (hasta.toEpochDay() - desde.toEpochDay()) + 1;
        return Math.min(DIAS_MES, dias);
    }

    public static BigDecimal tasaPension(String sistema, String afp) {
        return tasaPension(sistema, afp, "FLUJO");
    }

    public static BigDecimal tasaPension(String sistema, String afp, String tipoComision) {
        return tasaPension(sistema, afp, tipoComision, Parametros.REFERENCIALES);
    }

    public static BigDecimal tasaPension(String sistema, String afp, String tipoComision, Parametros parametros) {
        if ("ONP".equals(sistema)) {
            return parametros.tasaOnp();
        }
        if ("AFP".equals(sistema)) {
            BigDecimal comisionFlujo = tipoComision == null || "FLUJO".equals(tipoComision)
                    ? comisionAfp(afp, parametros) : BigDecimal.ZERO;
            return parametros.aporteAfp().add(parametros.primaAfp()).add(comisionFlujo);
        }
        throw new IllegalArgumentException("Sistema de pensiones no registrado");
    }

    public static Calculo calcular(BigDecimal sueldo, int diasLaborados, String sistema, String afp) {
        return calcular(sueldo, diasLaborados, sistema, afp, Parametros.REFERENCIALES);
    }

    /* Remuneración, pensión y EsSalud del mes. La renta de 5ta se agrega aparte porque depende del resto del año. */
    public static Calculo calcular(BigDecimal sueldo, int diasLaborados, String sistema, String afp, Parametros p) {
        return calcular(sueldo, diasLaborados, sistema, afp, p, BigDecimal.ZERO);
    }

    /* descuentoAsistencia: faltas, días sin goce y tardanzas; se resta de la remuneración antes de calcular
       pensión, EsSalud y renta (lo no trabajado no es remuneración) */
    public static Calculo calcular(BigDecimal sueldo, int diasLaborados, String sistema, String afp, Parametros p,
                                   BigDecimal descuentoAsistencia) {
        return calcular(sueldo, diasLaborados, sistema, afp, p, descuentoAsistencia, BigDecimal.ZERO);
    }

    /* adicionales: sobretiempo y compensación vacacional; son remuneración, así que pagan pensión, EsSalud y renta */
    public static Calculo calcular(BigDecimal sueldo, int diasLaborados, String sistema, String afp, Parametros p,
                                   BigDecimal descuentoAsistencia, BigDecimal adicionales) {
        return calcular(sueldo, diasLaborados, sistema, afp, "FLUJO", p, descuentoAsistencia, adicionales);
    }

    public static Calculo calcular(BigDecimal sueldo, int diasLaborados, String sistema, String afp,
                                   String tipoComision, Parametros p, BigDecimal descuentoAsistencia,
                                   BigDecimal adicionales) {
        BigDecimal bruto = proporcional(sueldo, diasLaborados).subtract(descuentoAsistencia).max(BigDecimal.ZERO)
                .add(adicionales).setScale(2, RoundingMode.HALF_UP);
        BigDecimal tasa = tasaPension(sistema, afp, tipoComision, p);

        BigDecimal pension;
        if ("AFP".equals(sistema)) {
            // La prima de seguro solo se cobra hasta la remuneración máxima asegurable
            BigDecimal baseSeguro = bruto.min(p.rma());
            BigDecimal comisionFlujo = tipoComision == null || "FLUJO".equals(tipoComision)
                    ? comisionAfp(afp, p) : BigDecimal.ZERO;
            pension = bruto.multiply(p.aporteAfp().add(comisionFlujo))
                    .add(baseSeguro.multiply(p.primaAfp()))
                    .setScale(2, RoundingMode.HALF_UP);
        } else {
            pension = bruto.multiply(tasa).setScale(2, RoundingMode.HALF_UP);
        }

        // EsSalud no se calcula sobre menos que la remuneración mínima (proporcional a los días del mes)
        BigDecimal baseEssalud = bruto.max(proporcional(p.rmv(), diasLaborados));
        BigDecimal essalud = baseEssalud.multiply(p.tasaEssalud()).setScale(2, RoundingMode.HALF_UP);

        return new Calculo(diasLaborados, bruto, tasa, pension, essalud, BigDecimal.ZERO.setScale(2),
                bruto.subtract(pension));
    }

    /* Retención de renta de 5ta categoría del mes (procedimiento del art. 40 del Reglamento de la Ley del IR):
       1. Se proyecta el ingreso del año: lo percibido en meses anteriores + lo de este mes
          + el sueldo de los meses que faltan + las gratificaciones de julio y diciembre.
       2. Se restan 7 UIT y se aplica la escala (8 %, 14 %, 17 %, 20 % y 30 %).
       3. Al impuesto anual se le restan las retenciones de los meses indicados y se divide entre el número que
          corresponde al mes: ene-mar 12, abr 9, may-jul 8, ago 5, set-nov 4, dic lo que falte.
       retenidoPorMes: retención de cada mes anterior del mismo año (mes → monto). */
    public static BigDecimal retencionQuinta(int mes, BigDecimal remuneracionMes, BigDecimal sueldoMensual,
                                             BigDecimal percibidoMesesAnteriores, Map<Integer, BigDecimal> retenidoPorMes,
                                             Parametros p) {
        if (mes < 1 || mes > 12) {
            throw new IllegalArgumentException("Mes inválido: " + mes);
        }
        BigDecimal proyectada = percibidoMesesAnteriores
                .add(remuneracionMes)
                .add(sueldoMensual.multiply(BigDecimal.valueOf(12 - mes)))
                .add(sueldoMensual.multiply(BigDecimal.valueOf(GRATIFICACIONES_ANUALES)));
        BigDecimal impuestoAnual = impuestoAnual(proyectada, p.uit());

        int hastaMes;
        int divisor;
        if (mes <= 3) {
            hastaMes = 0;
            divisor = 12;
        } else if (mes == 4) {
            hastaMes = 3;
            divisor = 9;
        } else if (mes <= 7) {
            hastaMes = 4;
            divisor = 8;
        } else if (mes == 8) {
            hastaMes = 7;
            divisor = 5;
        } else if (mes <= 11) {
            hastaMes = 8;
            divisor = 4;
        } else {
            hastaMes = 11;
            divisor = 1;
        }
        BigDecimal retenido = retenidoPorMes.entrySet().stream()
                .filter(e -> e.getKey() <= hastaMes)
                .map(Map.Entry::getValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal retencion = impuestoAnual.subtract(retenido)
                .divide(BigDecimal.valueOf(divisor), 2, RoundingMode.HALF_UP);
        return retencion.signum() > 0 ? retencion : BigDecimal.ZERO.setScale(2);
    }

    /* Impuesto anual sobre la renta proyectada, después de deducir 7 UIT */
    public static BigDecimal impuestoAnual(BigDecimal rentaBrutaAnual, BigDecimal uit) {
        BigDecimal neta = rentaBrutaAnual.subtract(uit.multiply(DEDUCCION_UIT));
        BigDecimal impuesto = BigDecimal.ZERO;
        BigDecimal limiteAnterior = BigDecimal.ZERO;
        for (BigDecimal[] tramo : TRAMOS_RENTA) {
            if (neta.compareTo(limiteAnterior) <= 0) {
                break;
            }
            BigDecimal limite = tramo[0] == null ? null : uit.multiply(tramo[0]);
            BigDecimal tope = limite == null ? neta : neta.min(limite);
            impuesto = impuesto.add(tope.subtract(limiteAnterior).multiply(tramo[1]));
            if (limite == null) {
                break;
            }
            limiteAnterior = limite;
        }
        return impuesto.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal proporcional(BigDecimal mensual, int dias) {
        return dias >= DIAS_MES
                ? mensual.setScale(2, RoundingMode.HALF_UP)
                : mensual.multiply(BigDecimal.valueOf(dias)).divide(BigDecimal.valueOf(DIAS_MES), 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal comisionAfp(String afp, Parametros parametros) {
        BigDecimal comision = parametros.comisionesFlujo().get(afp);
        if (comision == null) {
            throw new IllegalArgumentException("AFP desconocida: " + afp);
        }
        return comision;
    }

    public static boolean afpValida(String afp) {
        return COMISION_AFP_REFERENCIAL.containsKey(afp);
    }
}
