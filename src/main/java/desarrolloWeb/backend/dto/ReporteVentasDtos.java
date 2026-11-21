package desarrolloWeb.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class ReporteVentasDtos {

    private ReporteVentasDtos() {
    }

    /* Ventas emitidas por cada usuario en el periodo (montos sin IGV y con IGV) */
    public record PorVendedor(String vendedor, long comprobantes, BigDecimal totalSinIgv, BigDecimal total) {
    }

    /* Lo vendido de cada producto o servicio en el periodo */
    public record PorProducto(String codigo, String descripcion, String unidad, BigDecimal cantidad,
                              BigDecimal totalSinIgv) {
    }

    /* Venta con mercadería que todavía no tiene guía de remisión */
    public record PorDespachar(Long ventaId, String numeroComprobante, LocalDate fecha, String cliente,
                               int lineas, BigDecimal total, String emitidaPor) {
    }

    /* Lo que Almacén necesita para preparar y despachar un pedido: productos y cantidades, sin precios ni montos.
       alistado: cuánto ya se sacó del estante (escaneado o a mano). */
    public record LineaDespacho(int orden, Long productoId, String codigo, String codigoBarras, String descripcion,
                                String unidad, BigDecimal cantidad, BigDecimal alistado) {
    }

    /* estadoAlistamiento: PENDIENTE (nadie empezó), EN_PROCESO o LISTO (completo, se puede despachar) */
    public record Despacho(Long ventaId, String numeroComprobante, LocalDate fecha, String documentoCliente, String cliente,
                           String emitidaPor, java.util.List<LineaDespacho> items, String estadoAlistamiento,
                           String alistadoPor, java.time.LocalDateTime listoEn, int unidadesPedidas, int unidadesAlistadas) {
    }

    /* Resultado de un escaneo: el pedido actualizado y qué se sumó */
    public record Escaneo(Despacho despacho, String producto, BigDecimal alistado, BigDecimal cantidad, boolean completo) {
    }
}
