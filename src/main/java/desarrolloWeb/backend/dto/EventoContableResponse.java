package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.EventoContablePendiente;

import java.time.LocalDateTime;

public record EventoContableResponse(Long id, String eventoTipo, String origenTipo, Long origenId,
                                     EventoContablePendiente.Estado estado, int intentos,
                                     String ultimoError, LocalDateTime creadoEn, LocalDateTime procesadoEn) {
    public static EventoContableResponse de(EventoContablePendiente p) {
        return new EventoContableResponse(p.getId(), p.getEventoTipo(), p.getOrigenTipo(), p.getOrigenId(),
                p.getEstado(), p.getIntentos(), p.getUltimoError(), p.getCreadoEn(), p.getProcesadoEn());
    }
}
