package desarrolloWeb.backend.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class MetaDtos {

    private MetaDtos() {
    }

    /* porcentajes como fracción: 0.03 = 3 %; umbral 1 = 100 % de la meta */
    public record MetaRequest(
            @NotNull(message = "Indica la meta") @DecimalMin(value = "0", message = "La meta no puede ser negativa")
            @Digits(integer = 10, fraction = 2) BigDecimal meta,
            @NotNull(message = "Indica el porcentaje de comisión") @DecimalMin("0")
            @DecimalMax(value = "0.5", message = "La comisión máxima es 50 %") BigDecimal porcentajeComision,
            @DecimalMin("0") @DecimalMax(value = "2", message = "El umbral máximo es 200 %") BigDecimal umbral) {
    }

    public record ProgramarPagoRequest(@NotNull(message = "Indica la fecha de pago") LocalDate fechaPago) {
    }

    /* vendido = ventas emitidas sin IGV del mes − notas de crédito del mes sobre sus ventas */
    public record AvanceVendedor(String usuario, String nombre, int anio, int mes, int comprobantes, BigDecimal vendido,
                                 BigDecimal notasCredito, BigDecimal neto, BigDecimal meta, BigDecimal porcentajeComision,
                                 BigDecimal umbral, BigDecimal avance, boolean alcanzaUmbral, BigDecimal comision,
                                 Long pagoId, String estadoPago, boolean tieneFicha) {
    }
}
