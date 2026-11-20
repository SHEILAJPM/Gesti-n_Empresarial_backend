package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.Ausencia;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class AusenciaDtos {

    private AusenciaDtos() {
    }

    /* trabajadorId solo lo usa RRHH; en "Mi espacio" se toma de la sesión */
    public record AusenciaRequest(
            Long trabajadorId,
            @NotNull(message = "Elige el tipo") Ausencia.Tipo tipo,
            @NotNull(message = "Indica desde qué día") LocalDate desde,
            @NotNull(message = "Indica hasta qué día") LocalDate hasta,
            @Size(max = 300, message = "El motivo admite hasta 300 caracteres") String motivo) {
    }

    public record ResolverRequest(
            @NotNull(message = "Indica si se aprueba o se rechaza") Boolean aprobar,
            @Size(max = 300, message = "El comentario admite hasta 300 caracteres") String comentario) {
    }

    public record AusenciaResponse(Long id, Long trabajadorId, String trabajador, String area, Ausencia.Tipo tipo,
                                   String tipoTexto, boolean conGoce, LocalDate desde, LocalDate hasta, int dias,
                                   String motivo, Ausencia.Estado estado, String solicitadaPor,
                                   LocalDateTime solicitadaEn, String resueltaPor, LocalDateTime resueltaEn,
                                   String comentario) {
    }

    /* Vacaciones del año: 30 días por año de servicio (DL 713) */
    public record SaldoVacaciones(int anio, int diasAnuales, int usados, int pendientes, int disponibles) {
    }
}
