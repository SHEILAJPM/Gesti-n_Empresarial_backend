package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.Asiento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class AsientoDtos {
    private AsientoDtos() {}

    public record LineaRequest(
            @NotNull Long cuentaId,
            Long centroCostoId,
            @Size(max = 250) String glosa,
            @NotNull @Digits(integer = 12, fraction = 2) @DecimalMin("0.00") BigDecimal debe,
            @NotNull @Digits(integer = 12, fraction = 2) @DecimalMin("0.00") BigDecimal haber,
            @Size(max = 20) String documentoTercero,
            @Size(max = 40) String comprobanteRef) {}

    public record CrearRequest(
            @NotNull LocalDate fecha,
            @NotNull Long diarioId,
            @NotBlank @Size(max = 300) String glosa,
            @NotBlank @Size(max = 30) String origenTipo,
            Long origenId,
            @NotBlank @Pattern(regexp = "[A-Z]{3}") String moneda,
            @NotNull @Digits(integer = 4, fraction = 4) @DecimalMin(value = "0.0001") BigDecimal tipoCambio,
            @NotEmpty List<@Valid LineaRequest> lineas) {}

    public record PeriodoRequest(@NotBlank @Size(max = 300) String observacion) {}
    public record ReversoRequest(@NotNull LocalDate fecha, @NotBlank @Size(max = 300) String glosa) {}

    public record LineaResponse(int orden, String cuentaCodigo, String cuentaNombre, String centroCosto,
                                String glosa, BigDecimal debe, BigDecimal haber,
                                String documentoTercero, String comprobanteRef) {}

    public record Response(Long id, String numeroAsiento, LocalDate fecha, int anio, int mes,
                           String diario, String glosa, String origenTipo, Long origenId,
                           Asiento.Estado estado, Long reversoDeId, String moneda, BigDecimal tipoCambio,
                           BigDecimal totalDebe, BigDecimal totalHaber, String creadoPor, LocalDateTime creadoEn,
                           List<LineaResponse> lineas) {}
}
