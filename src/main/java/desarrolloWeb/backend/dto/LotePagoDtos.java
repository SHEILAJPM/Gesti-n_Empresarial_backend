package desarrolloWeb.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class LotePagoDtos {
    private LotePagoDtos() {}

    public enum Canal { BANCO, BILLETERA }

    public record CrearLoteRequest(
            @NotNull Canal canal,
            @NotBlank @Size(max = 20) String bancoOrigen,
            @NotBlank @Size(max = 40) String cuentaCargo,
            @NotNull LocalDate fechaProceso,
            @NotEmpty @Size(max = 1000) List<@NotNull Long> pagoIds) {}

    public record LoteResponse(Long id, String codigoLote, Canal canal, String bancoOrigen, String cuentaCargo,
                               LocalDate fechaProceso, int cantidadPagos, BigDecimal montoTotal,
                               String nombreArchivo, String generadoPor, LocalDateTime generadoEn,
                               String contenidoTxt) {}
}
