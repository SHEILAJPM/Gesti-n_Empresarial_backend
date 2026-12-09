package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.Derechohabiente;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class DerechohabienteDtos {
    private DerechohabienteDtos() {}

    public record Request(
            @NotBlank @Size(max = 150) String nombres,
            @NotBlank @Pattern(regexp = "^(DNI|CE|PASAPORTE)$") String tipoDocumento,
            @NotBlank @Pattern(regexp = "^(\\d{8}|[A-Za-z0-9]{9,12})$") String documento,
            @NotNull Derechohabiente.Parentesco parentesco,
            LocalDate fechaNacimiento,
            boolean estudiante,
            boolean generaAsignacion) {}

    public record Response(Long id, Long trabajadorId, String nombres, String tipoDocumento,
                           String documento, Derechohabiente.Parentesco parentesco, LocalDate fechaNacimiento,
                           boolean estudiante, boolean generaAsignacion, boolean vigente, LocalDateTime creadoEn) {
        public static Response de(Derechohabiente d) {
            return new Response(d.getId(), d.getTrabajadorId(), d.getNombres(), d.getTipoDocumento(), d.getDocumento(),
                    d.getParentesco(), d.getFechaNacimiento(), d.isEstudiante(), d.isGeneraAsignacion(),
                    d.isVigente(), d.getCreadoEn());
        }
    }
}
