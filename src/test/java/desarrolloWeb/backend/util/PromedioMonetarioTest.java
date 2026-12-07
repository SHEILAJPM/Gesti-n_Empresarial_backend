package desarrolloWeb.backend.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("PromedioMonetario")
class PromedioMonetarioTest {

    @Test
    @DisplayName("divide con BigDecimal y redondea a 2 decimales (HALF_UP)")
    void redondeaADosDecimales() {
        assertEquals(new BigDecimal("233.33"), PromedioMonetario.promedio(new BigDecimal("700.00"), 3));
        assertEquals(new BigDecimal("0.01"), PromedioMonetario.promedio(new BigDecimal("0.01"), 1));
        assertEquals(new BigDecimal("1.01"), PromedioMonetario.promedio(new BigDecimal("2.01"), 2));
    }

    @Test
    @DisplayName("sin elementos el promedio es 0.00")
    void sinElementos() {
        assertEquals(new BigDecimal("0.00"), PromedioMonetario.promedio(new BigDecimal("100.00"), 0));
        assertEquals(new BigDecimal("0.00"), PromedioMonetario.promedio(null, 0));
    }

    @Test
    @DisplayName("una suma negativa es un error de programación")
    void sumaNegativa() {
        assertThrows(IllegalArgumentException.class,
                () -> PromedioMonetario.promedio(new BigDecimal("-1.00"), 1));
    }
}
