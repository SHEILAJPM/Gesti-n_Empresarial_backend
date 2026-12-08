package desarrolloWeb.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AnularCompraRequest(
        @NotBlank(message = "El motivo de anulación es obligatorio")
        @Size(max = 300, message = "El motivo admite hasta 300 caracteres")
        String motivo) {
}
