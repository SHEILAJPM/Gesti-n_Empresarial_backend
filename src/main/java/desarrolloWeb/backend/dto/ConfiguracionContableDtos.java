package desarrolloWeb.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class ConfiguracionContableDtos {
    private ConfiguracionContableDtos() {}

    public record CuentaRequest(@NotBlank @Size(max = 20) String codigo,
                                @NotBlank @Size(max = 180) String nombre,
                                @NotBlank String tipo, @NotBlank String naturaleza,
                                @NotNull Integer nivel, Long cuentaPadreId,
                                boolean aceptaMovimiento, boolean requiereCentroCosto,
                                @NotBlank String rubroEeff) {}

    public record DiarioRequest(@NotBlank @Size(max = 10) String codigo,
                                @NotBlank @Size(max = 100) String nombre,
                                @Size(max = 10) String codigoSunat) {}

    public record ReglaLineaRequest(@NotNull Integer orden, @NotBlank String lado,
                                    @NotNull Long cuentaId, Long centroCostoId,
                                    @NotBlank String formulaMonto,
                                    @NotBlank @Size(max = 200) String glosaPlantilla) {}

    public record ReglaRequest(@NotBlank @Size(max = 50) String codigo,
                               @NotBlank @Size(max = 30) String eventoTipo,
                               @Size(max = 40) String subtipo,
                               @NotNull Long diarioId,
                               @NotBlank @Size(max = 200) String descripcion,
                               @NotEmpty List<@Valid ReglaLineaRequest> lineas) {}

    public record CuentaResponse(Long id, String codigo, String nombre, String tipo, String naturaleza,
                                 int nivel, Long cuentaPadreId, boolean aceptaMovimiento,
                                 boolean requiereCentroCosto, String rubroEeff, boolean activo) {}
    public record DiarioResponse(Long id, String codigo, String nombre, String codigoSunat, boolean activo) {}
    public record ReglaLineaResponse(int orden, String lado, String cuentaCodigo, String centroCostoCodigo,
                                     String formulaMonto, String glosaPlantilla) {}
    public record ReglaResponse(Long id, String codigo, String eventoTipo, String subtipo, String diarioCodigo,
                                String descripcion, boolean activo, List<ReglaLineaResponse> lineas) {}
}
