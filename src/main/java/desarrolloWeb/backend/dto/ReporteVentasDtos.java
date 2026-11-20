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
}
