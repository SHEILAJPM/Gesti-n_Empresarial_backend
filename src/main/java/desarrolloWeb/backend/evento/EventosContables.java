package desarrolloWeb.backend.evento;

import desarrolloWeb.backend.entity.MovimientoStock;
import desarrolloWeb.backend.entity.TipoComprobante;
import desarrolloWeb.backend.entity.TipoNota;

import java.math.BigDecimal;
import java.time.LocalDate;

/* Eventos de dominio publicados por los módulos operativos para que el motor contable
   genere asientos de forma desacoplada según las reglas configuradas. */
public final class EventosContables {

    private EventosContables() {
    }

    public record VentaContabilizableEvent(
            Long ventaId,
            String numeroComprobante,
            LocalDate fecha,
            TipoComprobante tipoComprobante,
            BigDecimal base,
            BigDecimal igv,
            BigDecimal total,
            String documentoCliente,
            String usuario,
            boolean esAnulacion) {
    }

    public record CompraContabilizableEvent(
            Long compraId,
            String numeroComprobante,
            LocalDate fecha,
            BigDecimal base,
            BigDecimal igv,
            BigDecimal total,
            String rucProveedor,
            String usuario,
            boolean esAnulacion) {
        public CompraContabilizableEvent(Long compraId, String numeroComprobante, LocalDate fecha,
                                         BigDecimal base, BigDecimal igv, BigDecimal total,
                                         String rucProveedor, String usuario) {
            this(compraId, numeroComprobante, fecha, base, igv, total, rucProveedor, usuario, false);
        }
    }

    public record CobroContabilizableEvent(
            Long cobroId,
            Long ventaId,
            String numeroComprobante,
            LocalDate fecha,
            BigDecimal monto,
            String medio,
            String referencia,
            String documentoCliente,
            String usuario) {
    }

    public record PagoContabilizableEvent(
            Long pagoId,
            String tipoBeneficiario,
            String documentoBeneficiario,
            String concepto,
            LocalDate fecha,
            BigDecimal monto,
            String usuario) {
    }

    public record NotaContabilizableEvent(
            Long notaId,
            TipoNota tipo,
            String numeroNota,
            String numeroVentaRef,
            LocalDate fecha,
            BigDecimal base,
            BigDecimal igv,
            BigDecimal total,
            String documentoCliente,
            String usuario) {
    }

    public record MovimientoInventarioContabilizableEvent(
            Long movimientoId,
            MovimientoStock.Tipo tipo,
            MovimientoStock.Motivo motivo,
            LocalDate fecha,
            String codigoProducto,
            String descripcionProducto,
            BigDecimal cantidad,
            BigDecimal costoTotal,
            String referencia,
            String usuario) {
    }

    public record DepreciacionContabilizableEvent(
            Long depreciacionId,
            Long activoId,
            String codigoActivo,
            String nombreActivo,
            LocalDate fecha,
            BigDecimal monto,
            Long centroCostoId,
            Long cuentaGastoId,
            Long cuentaDepAcumId,
            String usuario) {
    }

    public record ConciliacionContabilizableEvent(
            Long movimientoBancarioId,
            String subtipo,
            LocalDate fecha,
            BigDecimal monto,
            String descripcion,
            String referencia,
            Long cuentaContraparteId,
            String usuario) {
    }
}
