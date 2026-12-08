package desarrolloWeb.backend.util;

import java.time.LocalDate;

/** Comprueba el límite inclusivo de días calendario para comunicar una baja de CPE. */
public final class PlazoBaja {

    private PlazoBaja() { }

    public static boolean permite(LocalDate fechaEmision, LocalDate hoy, int dias) {
        if (fechaEmision == null || hoy == null) throw new IllegalArgumentException("Las fechas son obligatorias");
        if (dias < 0) throw new IllegalArgumentException("El plazo no puede ser negativo");
        return !hoy.isBefore(fechaEmision) && !hoy.isAfter(fechaEmision.plusDays(dias));
    }
}
