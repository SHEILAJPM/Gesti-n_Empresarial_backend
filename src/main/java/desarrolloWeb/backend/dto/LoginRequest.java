package desarrolloWeb.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record LoginRequest(
        @NotBlank(message = "Ingresa tu usuario") String usuario,
        @NotBlank(message = "Ingresa tu contraseña") String clave,
        @Pattern(regexp = "^$|^[0-9]{6}$", message = "El código MFA debe tener seis dígitos") String codigoMfa) {
    public LoginRequest(String usuario, String clave) { this(usuario, clave, null); }
}
