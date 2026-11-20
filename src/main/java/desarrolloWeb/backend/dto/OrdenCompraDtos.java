package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.dto.CotizacionDtos.Linea;
import desarrolloWeb.backend.dto.CotizacionDtos.LineaResponse;
import desarrolloWeb.backend.entity.OrdenCompra;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class OrdenCompraDtos {

    private OrdenCompraDtos() {
    }

    public record OrdenRequest(
            @NotBlank(message = "El RUC del proveedor es obligatorio")
            @Pattern(regexp = "^(10|15|17|20)\\d{9}$", message = "RUC de 11 dígitos") String rucProveedor,
            LocalDate fechaEntrega,
            @Size(max = 500, message = "Las observaciones admiten hasta 500 caracteres") String observaciones,
            @NotEmpty(message = "Agrega al menos una línea") @Size(max = 100, message = "Hasta 100 líneas")
            List<@Valid Linea> items) {
    }

    /* Llegó la mercadería con la factura del proveedor */
    public record RecibirRequest(
            @NotBlank(message = "Escribe el número de la factura del proveedor")
            @Pattern(regexp = "^F\\d{3}-\\d{1,10}$", message = "La factura debe tener el formato F001-123") String numeroFactura,
            @NotNull(message = "Indica la fecha de la factura") @PastOrPresent(message = "La fecha no puede ser futura") LocalDate fechaFactura,
            // Si la factura difiere de la orden (precio final); null = el monto de la orden
            @Positive(message = "El monto debe ser mayor a cero") @Digits(integer = 10, fraction = 2, message = "Hasta 2 decimales")
            BigDecimal montoSinIgv,
            Long almacenId) {
    }

    public record OrdenResponse(Long id, String numero, Long proveedorId, String rucProveedor, String proveedor,
                                LocalDate fecha, LocalDate fechaEntrega, OrdenCompra.Estado estado, boolean atrasada,
                                String observaciones, BigDecimal montoSinIgv, BigDecimal igv, BigDecimal montoTotal,
                                String creadaPor, LocalDateTime creadaEn, String aprobadaPor, LocalDateTime aprobadaEn,
                                String recibidaPor, LocalDateTime recibidaEn, Long compraId, Long almacenId,
                                int cantidadItems, List<LineaResponse> items) {
    }
}
