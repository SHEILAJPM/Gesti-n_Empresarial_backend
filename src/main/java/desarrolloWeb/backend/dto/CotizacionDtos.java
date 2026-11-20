package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.Cotizacion;
import desarrolloWeb.backend.entity.FormaPago;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class CotizacionDtos {

    private CotizacionDtos() {
    }

    /* Línea de una cotización u orden de compra: producto del catálogo o escrita a mano. precio = sin IGV */
    public record Linea(
            Long productoId,
            @Size(max = 30, message = "El código admite hasta 30 caracteres") String codigo,
            @NotBlank(message = "Cada línea necesita una descripción")
            @Size(max = 250, message = "La descripción no puede superar 250 caracteres") String descripcion,
            @NotBlank(message = "Cada línea necesita una unidad") String unidad,
            @NotNull(message = "Cada línea necesita una cantidad") @Positive(message = "La cantidad debe ser mayor a cero")
            @Digits(integer = 9, fraction = 3, message = "La cantidad admite hasta 3 decimales") BigDecimal cantidad,
            @NotNull(message = "Cada línea necesita un precio") @DecimalMin(value = "0", message = "El precio no puede ser negativo")
            @Digits(integer = 10, fraction = 2, message = "El precio admite hasta 2 decimales") BigDecimal precio) {
    }

    public record CotizacionRequest(
            @NotBlank(message = "El documento del cliente es obligatorio")
            @Pattern(regexp = "^(\\d{8}|\\d{11})$", message = "DNI de 8 dígitos o RUC de 11") String documentoCliente,
            @NotNull(message = "Indica hasta cuándo es válida") LocalDate validaHasta,
            @Size(max = 500, message = "Las observaciones admiten hasta 500 caracteres") String observaciones,
            @NotEmpty(message = "Agrega al menos una línea") @Size(max = 100, message = "Hasta 100 líneas")
            List<@Valid Linea> items) {
    }

    /* Al convertir: forma de pago y, si es al crédito, sus cuotas; almacén del que sale la mercadería */
    public record ConvertirRequest(FormaPago formaPago, @Valid List<VentaRequest.Cuota> cuotas, Long almacenId) {
    }

    public record LineaResponse(int orden, Long productoId, String codigo, String descripcion, String unidad,
                                BigDecimal cantidad, BigDecimal precio, BigDecimal subtotal) {
    }

    public record CotizacionResponse(Long id, String numero, Long clienteId, String documentoCliente, String cliente,
                                     LocalDate fecha, LocalDate validaHasta, Cotizacion.Estado estado, boolean vencida,
                                     String observaciones, BigDecimal montoSinIgv, BigDecimal igv, BigDecimal montoTotal,
                                     BigDecimal tasaAplicada, String creadaPor, LocalDateTime creadaEn, Long ventaId,
                                     int cantidadItems, List<LineaResponse> items) {
    }
}
