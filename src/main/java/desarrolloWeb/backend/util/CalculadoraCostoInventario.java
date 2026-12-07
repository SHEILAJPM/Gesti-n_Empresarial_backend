package desarrolloWeb.backend.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Funciones puras para costo promedio ponderado móvil. */
public final class CalculadoraCostoInventario {
    public static final int ESCALA_COSTO = 4;
    private static final RoundingMode REDONDEO = RoundingMode.HALF_UP;

    private CalculadoraCostoInventario() { }

    public static BigDecimal promedio(BigDecimal cantidadAnterior, BigDecimal costoAnterior,
                                      BigDecimal cantidadIngreso, BigDecimal costoIngreso) {
        validarNoNegativo(cantidadAnterior, "La cantidad anterior");
        validarNoNegativo(costoAnterior, "El costo anterior");
        validarNoNegativo(cantidadIngreso, "La cantidad de ingreso");
        validarNoNegativo(costoIngreso, "El costo de ingreso");
        BigDecimal cantidadTotal = cantidadAnterior.add(cantidadIngreso);
        if (cantidadTotal.signum() == 0) return BigDecimal.ZERO.setScale(ESCALA_COSTO, REDONDEO);
        return cantidadAnterior.multiply(costoAnterior).add(cantidadIngreso.multiply(costoIngreso))
                .divide(cantidadTotal, ESCALA_COSTO, REDONDEO);
    }

    public static BigDecimal total(BigDecimal cantidad, BigDecimal costoUnitario) {
        validarNoNegativo(cantidad, "La cantidad");
        validarNoNegativo(costoUnitario, "El costo unitario");
        return cantidad.multiply(costoUnitario).setScale(ESCALA_COSTO, REDONDEO);
    }

    private static void validarNoNegativo(BigDecimal valor, String campo) {
        if (valor == null || valor.signum() < 0) throw new IllegalArgumentException(campo + " no puede ser negativo ni nulo");
    }
}
