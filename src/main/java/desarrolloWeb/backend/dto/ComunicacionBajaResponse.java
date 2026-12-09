package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.ComunicacionBaja;
import desarrolloWeb.backend.entity.EstadoBaja;

import java.time.LocalDateTime;

/* Baja del comprobante: si la venta se anuló y SUNAT todavía no confirma, queda PENDIENTE o ERROR. */
public record ComunicacionBajaResponse(
        EstadoBaja estado,
        int intentos,
        LocalDateTime fechaUltimoIntento,
        LocalDateTime fechaSiguienteIntento,
        LocalDateTime fechaAceptacion,
        String mensaje) {

    public static ComunicacionBajaResponse de(ComunicacionBaja baja) {
        return new ComunicacionBajaResponse(baja.getEstado(), baja.getIntentos(), baja.getFechaUltimoIntento(),
                baja.getFechaSiguienteIntento(), baja.getFechaAceptacion(), baja.getMensaje());
    }

    public static ComunicacionBajaResponse noRequerida() {
        return new ComunicacionBajaResponse(EstadoBaja.NO_REQUERIDA, 0, null, null, null, null);
    }
}
