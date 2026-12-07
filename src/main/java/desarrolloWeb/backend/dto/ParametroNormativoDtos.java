package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.ParametroNormativo.Categoria;
import desarrolloWeb.backend.entity.ParametroNormativo.TipoDato;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class ParametroNormativoDtos {

    private ParametroNormativoDtos() {
    }

    public record ParametroResponse(
            Long id,
            String codigo,
            Categoria categoria,
            String valor,
            TipoDato tipoDato,
            String descripcion,
            LocalDate vigenteDesde,
            LocalDate vigenteHasta,
            String fuenteNormativa,
            boolean activo,
            String actualizadoPor,
            LocalDateTime actualizadoEn) {
    }

    public record ActualizarParametroRequest(
            @NotBlank(message = "El valor del parámetro es obligatorio")
            @Size(max = 100, message = "El valor no puede superar 100 caracteres")
            String valor,
            LocalDate vigenteDesde,
            LocalDate vigenteHasta,
            @Size(max = 250, message = "La fuente normativa no puede superar 250 caracteres")
            String fuenteNormativa,
            Boolean activo) {
    }

    public record CrearParametroRequest(
            @NotBlank(message = "El código es obligatorio")
            @Size(max = 60, message = "El código no puede superar 60 caracteres")
            String codigo,
            @NotNull(message = "La categoría es obligatoria")
            Categoria categoria,
            @NotBlank(message = "El valor es obligatorio")
            @Size(max = 100, message = "El valor no puede superar 100 caracteres")
            String valor,
            @NotNull(message = "El tipo de dato es obligatorio")
            TipoDato tipoDato,
            @NotBlank(message = "La descripción es obligatoria")
            @Size(max = 300, message = "La descripción no puede superar 300 caracteres")
            String descripcion,
            @NotNull(message = "La fecha de inicio de vigencia es obligatoria")
            LocalDate vigenteDesde,
            LocalDate vigenteHasta,
            @Size(max = 250, message = "La fuente normativa no puede superar 250 caracteres")
            String fuenteNormativa) {
    }
}
