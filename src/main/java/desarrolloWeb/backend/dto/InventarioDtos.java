package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.MovimientoStock.Motivo;
import desarrolloWeb.backend.entity.MovimientoStock.Tipo;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class InventarioDtos {

    private InventarioDtos() {
    }

    public enum EstadoStock { SIN_STOCK, BAJO, NORMAL }

    /* AJUSTE: cada línea trae el conteo físico y se registra la diferencia */
    /* TRASLADO: pasa mercadería del almacén de origen (almacenId) al de destino (almacenDestinoId) */
    public enum Operacion { ENTRADA, SALIDA, AJUSTE, TRASLADO }

    public record StockEnAlmacen(Long almacenId, String almacen, BigDecimal stock) {
    }

    public record AlmacenResponse(Long id, String codigo, String nombre, String direccion, Long sedeId, boolean principal,
                                  boolean activo, int productosConStock) {
    }

    public record AlmacenRequest(
            @jakarta.validation.constraints.NotBlank(message = "El código es obligatorio")
            @jakarta.validation.constraints.Pattern(regexp = "^[A-Z0-9-]{2,20}$", message = "Código de 2 a 20 letras mayúsculas, números o guiones")
            String codigo,
            @jakarta.validation.constraints.NotBlank(message = "El nombre es obligatorio")
            @jakarta.validation.constraints.Size(max = 100, message = "El nombre admite hasta 100 caracteres") String nombre,
            @jakarta.validation.constraints.Size(max = 200, message = "La dirección admite hasta 200 caracteres") String direccion,
            Long sedeId) {
    }

    public record ProductoStock(Long id, String codigo, String descripcion, String unidad, boolean activo,
                                BigDecimal stock, BigDecimal stockMinimo, EstadoStock estado,
                                LocalDateTime ultimoMovimiento, List<StockEnAlmacen> porAlmacen, String codigoBarras) {
    }

    public record Movimiento(Long id, LocalDateTime fecha, Tipo tipo, Motivo motivo, String motivoTexto,
                             BigDecimal cantidad, BigDecimal saldo, String referencia, String observacion,
                             String registradoPor, Long ventaId, Long compraId, Long productoId, String producto,
                             Long almacenId, String almacen, BigDecimal saldoAlmacen,
                             BigDecimal costoUnitario, BigDecimal costoTotal) {
    }

    public record Kardex(ProductoStock producto, BigDecimal entradas, BigDecimal salidas,
                         List<Movimiento> movimientos) {
    }

    public record Linea(
            @NotNull(message = "Elige el producto")
            Long productoId,
            @NotNull(message = "Indica la cantidad")
            @DecimalMin(value = "0", message = "La cantidad no puede ser negativa")
            @Digits(integer = 9, fraction = 3, message = "La cantidad admite hasta 9 enteros y 3 decimales")
            BigDecimal cantidad,
            @jakarta.validation.constraints.DecimalMin(value = "0.0001", message = "El costo unitario debe ser mayor a cero")
            @Digits(integer = 10, fraction = 4, message = "El costo admite hasta 10 enteros y 4 decimales")
            BigDecimal costoUnitario) {
        public Linea(Long productoId, BigDecimal cantidad) { this(productoId, cantidad, null); }
    }

    public record MovimientoRequest(
            @NotNull(message = "Indica si es un ingreso, una salida o un ajuste")
            Operacion operacion,
            Motivo motivo,
            Long compraId,
            @Size(max = 80, message = "La referencia admite hasta 80 caracteres")
            String referencia,
            @Size(max = 200, message = "La observación admite hasta 200 caracteres")
            String observacion,
            @NotEmpty(message = "Agrega al menos un producto")
            @Size(max = 100, message = "Hasta 100 productos por movimiento")
            List<@Valid Linea> lineas,
            // Almacén donde se registra (null = principal); en TRASLADO es el de origen
            Long almacenId,
            Long almacenDestinoId) {

        public MovimientoRequest(Operacion operacion, Motivo motivo, Long compraId, String referencia, String observacion,
                                 List<Linea> lineas) {
            this(operacion, motivo, compraId, referencia, observacion, lineas, null, null);
        }
    }

    /* Compras recientes para vincular un ingreso; ingresada = ya tiene un ingreso registrado */
    public record CompraParaIngreso(Long id, String numeroComprobante, String proveedor, LocalDate fecha,
                                    boolean ingresada) {
    }

    /* Motivos que se registran a mano, con su texto */
    public record Motivos(Map<Motivo, String> entrada, Map<Motivo, String> salida) {
    }
}
