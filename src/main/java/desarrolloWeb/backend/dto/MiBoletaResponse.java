package desarrolloWeb.backend.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record MiBoletaResponse(Integer anio, Integer mes, LocalDate fechaPago, LocalDateTime recibidaEn,
                               String recibidaPor, PlanillaResponse.Detalle detalle) {
}
