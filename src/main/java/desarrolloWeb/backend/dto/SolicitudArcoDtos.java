package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.SolicitudArco;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public final class SolicitudArcoDtos {
    private SolicitudArcoDtos() {}

    public record CrearRequest(
            @NotNull SolicitudArco.TipoDerecho tipoDerecho,
            @NotBlank @Size(max = 20) String titularTipo,
            @NotBlank @Size(max = 20) @Pattern(regexp = "[A-Za-z0-9-]{6,20}") String titularDocumento,
            @NotBlank @Size(max = 150) String titularNombre,
            @Email @Size(max = 255) String correoContacto,
            @NotBlank @Size(max = 400) String detalleSolicitud
    ) {}

    public record TramitarRequest(
            @NotNull SolicitudArco.Estado estado,
            @NotBlank @Size(max = 500) String respuesta
    ) {}

    public record Seguimiento(String codigoSeguimiento, SolicitudArco.TipoDerecho tipoDerecho,
                              SolicitudArco.Estado estado, LocalDate fechaSolicitud,
                              LocalDate fechaLimiteRespuesta, String respuesta) {
        public static Seguimiento desde(SolicitudArco solicitud) {
            return new Seguimiento(solicitud.getCodigoSeguimiento(), solicitud.getTipoDerecho(),
                    solicitud.getEstado(), solicitud.getFechaSolicitud(), solicitud.getFechaLimiteRespuesta(),
                    solicitud.getRespuesta());
        }
    }

    public record AdminResponse(Long id, String codigoSeguimiento, SolicitudArco.TipoDerecho tipoDerecho,
                                String titularTipo, String titularDocumento, String titularNombre,
                                String correoContacto, String detalleSolicitud, SolicitudArco.Estado estado,
                                LocalDate fechaSolicitud, LocalDate fechaLimiteRespuesta, String respuesta,
                                String atendidaPor, java.time.LocalDateTime atendidaEn) {
        public static AdminResponse desde(SolicitudArco solicitud) {
            return new AdminResponse(solicitud.getId(), solicitud.getCodigoSeguimiento(), solicitud.getTipoDerecho(),
                    solicitud.getTitularTipo(), solicitud.getTitularDocumento(), solicitud.getTitularNombre(),
                    solicitud.getCorreoContacto(), solicitud.getDetalleSolicitud(), solicitud.getEstado(),
                    solicitud.getFechaSolicitud(), solicitud.getFechaLimiteRespuesta(), solicitud.getRespuesta(),
                    solicitud.getAtendidaPor(), solicitud.getAtendidaEn());
        }
    }
}
