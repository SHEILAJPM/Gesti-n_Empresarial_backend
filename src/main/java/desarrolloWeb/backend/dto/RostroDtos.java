package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.RostroTrabajador;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class RostroDtos {

    private RostroDtos() {
    }

    /* El trabajador registra su rostro: foto (JPEG en Base64), descriptor de 128 números y su consentimiento */
    public record RegistrarRostroRequest(
            @NotBlank(message = "Falta la foto") @Size(max = 900_000, message = "La foto pesa demasiado") String foto,
            @NotNull(message = "No se detectó un rostro en la foto") @Size(min = 128, max = 128, message = "No se detectó un rostro en la foto")
            List<Double> descriptor,
            @AssertTrue(message = "Debes aceptar el uso de tu rostro para verificar tu asistencia") boolean consentimiento) {
    }

    public record ResolverRequest(@NotNull Boolean aprobar,
                                  @Size(max = 200, message = "El motivo admite hasta 200 caracteres") String motivo) {
    }

    public record MiRostro(RostroTrabajador.Estado estado, LocalDateTime registradoEn, String motivoRechazo) {
    }

    public record RostroPendiente(Long trabajadorId, String nombres, String documento, String area,
                                  RostroTrabajador.Estado estado, LocalDateTime registradoEn) {
    }

    /* Marcación del portal que RRHH debe revisar */
    public record MarcacionPorVerificar(Long id, Long trabajadorId, String nombres, String documento, LocalDateTime fechaHora,
                                        String tipo, String motivo, BigDecimal distanciaFacial, Long fotoId,
                                        boolean tieneReferencia) {
    }
}
