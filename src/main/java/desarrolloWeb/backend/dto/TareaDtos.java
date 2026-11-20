package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.Tarea;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class TareaDtos {

    private TareaDtos() {
    }

    public record TareaRequest(
            @NotBlank(message = "Escribe qué hay que hacer")
            @Size(max = 150, message = "El título admite hasta 150 caracteres") String titulo,
            @Size(max = 1000, message = "La descripción admite hasta 1000 caracteres") String descripcion,
            @NotNull(message = "Elige a quién se asigna") Long trabajadorId,
            Tarea.Prioridad prioridad,
            LocalDate fechaLimite) {
    }

    /* El trabajador avanza su tarea: EN_PROCESO o HECHA (con comentario opcional) */
    public record EstadoRequest(
            @NotNull(message = "Indica el nuevo estado") Tarea.Estado estado,
            @Size(max = 500, message = "El comentario admite hasta 500 caracteres") String comentario) {
    }

    public record TareaResponse(Long id, String titulo, String descripcion, Long trabajadorId, String trabajador,
                                String area, Tarea.Prioridad prioridad, LocalDate fechaLimite, Tarea.Estado estado,
                                String creadaPor, LocalDateTime creadaEn, LocalDateTime actualizadaEn,
                                LocalDateTime completadaEn, String comentario, boolean vencida) {
    }

    /* Trabajador al que se le puede asignar una tarea */
    public record Asignable(Long id, String nombres, String cargo, String area) {
    }
}
