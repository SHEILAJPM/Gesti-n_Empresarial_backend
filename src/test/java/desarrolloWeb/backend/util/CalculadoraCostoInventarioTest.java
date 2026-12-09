package desarrolloWeb.backend.util;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CalculadoraCostoInventarioTest {
    @Test void calculaPromedioMovilAlIngresarCompra() {
        assertEquals(new BigDecimal("12.5000"), CalculadoraCostoInventario.promedio(
                new BigDecimal("10"), new BigDecimal("10.0000"), new BigDecimal("10"), new BigDecimal("15.0000")));
    }
    @Test void redondeaCostoDeSalidaExplicitamente() {
        assertEquals(new BigDecimal("3.7035"), CalculadoraCostoInventario.total(new BigDecimal("3"), new BigDecimal("1.2345")));
    }
    @Test void rechazaCostosNegativos() {
        assertThrows(IllegalArgumentException.class, () -> CalculadoraCostoInventario.total(BigDecimal.ONE, new BigDecimal("-1")));
    }
}
