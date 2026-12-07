package desarrolloWeb.backend.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/* Promedios de dinero con BigDecimal: nunca se pasa por Double (AVG de JPA devolvía Double y perdía precisión). */
public final class PromedioMonetario {

    private static final int ESCALA = 2;
    private static final RoundingMode REDONDEO = RoundingMode.HALF_UP;
    private static final BigDecimal CERO = BigDecimal.ZERO.setScale(ESCALA);

    private PromedioMonetario() {
    }

    /* suma / cantidad con 2 decimales; sin elementos el promedio es 0.00 */
    public static BigDecimal promedio(BigDecimal suma, long cantidad) {
        if (cantidad <= 0) {
            return CERO;
        }
        if (suma == null) {
            throw new IllegalArgumentException("La suma es obligatoria cuando hay elementos");
        }
        if (suma.signum() < 0) {
            throw new IllegalArgumentException("La suma no puede ser negativa");
        }
        return suma.divide(BigDecimal.valueOf(cantidad), ESCALA, REDONDEO);
    }
}
