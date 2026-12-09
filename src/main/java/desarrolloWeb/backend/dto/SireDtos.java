package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.PeriodoTributario;
import desarrolloWeb.backend.entity.SirePropuesta;
import desarrolloWeb.backend.entity.SirePropuestaItem;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class SireDtos {

    private SireDtos() {
    }

    public record ProblemaDto(String codigo, String severidad, String entidad, Long entidadId,
                              String comprobante, String mensaje) {
    }

    public record ValidacionPeriodoResponse(
            int anio,
            int mes,
            PeriodoTributario.Estado estadoPeriodo,
            boolean sireObligatorio,
            boolean validoVentas,
            boolean validoCompras,
            List<ProblemaDto> errores,
            List<ProblemaDto> advertencias) {
    }

    public record ImportarPropuestaRequest(
            @NotNull(message = "El año es obligatorio") @Min(2020) @Max(2100) Integer anio,
            @NotNull(message = "El mes es obligatorio") @Min(1) @Max(12) Integer mes,
            @NotNull(message = "El registro (RVIE o RCE) es obligatorio") SirePropuesta.Registro registro,
            @NotBlank(message = "El contenido de la propuesta SIRE es obligatorio") String contenido) {
    }

    public record GenerarPropuestaRequest(
            @NotNull(message = "El año es obligatorio") @Min(2020) @Max(2100) Integer anio,
            @NotNull(message = "El mes es obligatorio") @Min(1) @Max(12) Integer mes,
            @NotNull(message = "El registro (RVIE o RCE) es obligatorio") SirePropuesta.Registro registro) {
    }

    public record ConciliarPropuestaRequest(
            boolean aceptarDiferencias,
            @Size(max = 300, message = "La observación no puede superar 300 caracteres") String observacion) {
    }

    public record PeriodoTributarioResponse(
            int anio,
            int mes,
            PeriodoTributario.Estado estado,
            boolean sireObligatorio,
            boolean rvieConciliado,
            boolean rceConciliado,
            LocalDateTime rvieConciliadoEn,
            String rvieConciliadoPor,
            LocalDateTime rceConciliadoEn,
            String rceConciliadoPor,
            LocalDateTime cerradoEn,
            String cerradoPor,
            String observacion) {
    }

    public record SirePropuestaItemResponse(
            Long id,
            int orden,
            String tipoComprobante,
            String serie,
            String numero,
            LocalDate fechaEmision,
            String tipoDocContraparte,
            String documentoContraparte,
            String razonSocial,
            BigDecimal baseImponible,
            BigDecimal igv,
            BigDecimal importeTotal,
            String moneda,
            SirePropuestaItem.EstadoComprobante estadoComprobante,
            SirePropuestaItem.ResultadoCruce resultadoCruce,
            String refSistemaTipo,
            Long refSistemaId,
            BigDecimal baseSistema,
            BigDecimal igvSistema,
            BigDecimal totalSistema,
            String detalleDiferencia) {
    }

    public record SirePropuestaResponse(
            Long id,
            int anio,
            int mes,
            SirePropuesta.Registro registro,
            SirePropuesta.Origen origen,
            String ticket,
            SirePropuesta.Estado estado,
            BigDecimal totalPropuesta,
            BigDecimal totalSistema,
            int cantidadPropuesta,
            int cantidadSistema,
            int cantidadDiferencias,
            String generadaPor,
            LocalDateTime generadaEn,
            String conciliadaPor,
            LocalDateTime conciliadaEn,
            List<SirePropuestaItemResponse> items) {
    }
}
