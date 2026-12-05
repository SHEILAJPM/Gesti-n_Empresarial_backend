package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.DescuentoProgramado;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/* Sobretiempo, descuentos programados y acuerdos de reducción de vacaciones */
public final class NominaDtos {

    private NominaDtos() {
    }

    public record SobretiempoRequest(
            @NotNull(message = "Elige al trabajador") Long trabajadorId,
            @NotNull(message = "Indica el día") LocalDate fecha,
            @NotNull(message = "Indica las horas")
            @DecimalMin(value = "0.5", message = "El mínimo es media hora")
            @DecimalMax(value = "8", message = "No se registran más de 8 horas extra en un día") BigDecimal horas,
            @Size(max = 200, message = "El motivo admite hasta 200 caracteres") String motivo) {
    }

    public record SobretiempoResponse(Long id, Long trabajadorId, String trabajador, String area, LocalDate fecha,
                                      BigDecimal horas, BigDecimal horas25, BigDecimal horas35, BigDecimal importe,
                                      String motivo, String registradoPor, LocalDateTime registradoEn) {
    }

    public record DescuentoRequest(
            @NotNull(message = "Elige al trabajador") Long trabajadorId,
            @NotNull(message = "Elige el tipo de descuento") DescuentoProgramado.Tipo tipo,
            @DecimalMin(value = "0.01", message = "La cuota debe ser mayor que cero") BigDecimal cuota,
            @DecimalMin(value = "0.01", message = "El porcentaje debe ser mayor que cero")
            @DecimalMax(value = "60", message = "La retención por alimentos no puede pasar del 60 %") BigDecimal porcentaje,
            @DecimalMin(value = "0.01", message = "El monto del adelanto debe ser mayor que cero") BigDecimal saldo,
            @NotNull(message = "Indica desde qué mes se descuenta") LocalDate desde,
            LocalDate hasta,
            @NotBlank(message = "Indica el expediente judicial o el documento que autoriza el descuento")
            @Size(max = 150, message = "La referencia admite hasta 150 caracteres") String referencia) {
    }

    public record DescuentoResponse(Long id, Long trabajadorId, String trabajador, String area,
                                    DescuentoProgramado.Tipo tipo, String tipoTexto, BigDecimal cuota,
                                    BigDecimal porcentaje, BigDecimal saldo, LocalDate desde, LocalDate hasta,
                                    String referencia, boolean activo, String registradoPor,
                                    LocalDateTime registradoEn, String finalizadoPor, LocalDateTime finalizadoEn) {
    }

    public record AcuerdoRequest(
            @NotNull(message = "Elige al trabajador") Long trabajadorId,
            @NotNull(message = "Elige el periodo vacacional") LocalDate periodoDesde,
            @NotNull(message = "Indica cuántos días se reducen")
            @Min(value = 1, message = "Reduce al menos 1 día")
            @Max(value = 15, message = "La ley permite reducir hasta 15 días por periodo") Integer dias,
            @NotBlank(message = "Indica la referencia del acuerdo escrito")
            @Size(max = 150, message = "La referencia admite hasta 150 caracteres") String referencia,
            @NotNull(message = "Indica la fecha de pago de la compensación") LocalDate fechaPago) {
    }

    public record AcuerdoResponse(Long id, Long trabajadorId, String trabajador, String area, LocalDate periodoDesde,
                                  LocalDate periodoHasta, int dias, String referencia, LocalDate fechaPago,
                                  BigDecimal sueldoBase, BigDecimal compensacion, boolean anulado,
                                  String registradoPor, LocalDateTime registradoEn) {
    }
}
