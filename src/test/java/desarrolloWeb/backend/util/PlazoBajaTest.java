package desarrolloWeb.backend.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class PlazoBajaTest {

    @Test
    void limiteDeSieteDiasEsInclusivoYElDiaSiguienteYaVencio() {
        LocalDate emision = LocalDate.of(2026, 12, 1);
        assertTrue(PlazoBaja.permite(emision, emision, 7));
        assertTrue(PlazoBaja.permite(emision, emision.plusDays(7), 7));
        assertFalse(PlazoBaja.permite(emision, emision.plusDays(8), 7));
    }

    @Test
    void plazoCeroSoloPermiteElDiaDeEmision() {
        LocalDate emision = LocalDate.of(2026, 12, 1);
        assertTrue(PlazoBaja.permite(emision, emision, 0));
        assertFalse(PlazoBaja.permite(emision, emision.plusDays(1), 0));
    }

    @Test
    void noAceptaFechasAntesDeEmisionNiPlazosNegativos() {
        LocalDate emision = LocalDate.of(2026, 12, 1);
        assertFalse(PlazoBaja.permite(emision, emision.minusDays(1), 7));
        assertThrows(IllegalArgumentException.class, () -> PlazoBaja.permite(emision, emision, -1));
    }
}
