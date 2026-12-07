package desarrolloWeb.backend.util;

import desarrolloWeb.backend.dto.VentaRequest;
import desarrolloWeb.backend.entity.FormaPago;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/* La huella debe ser estable ante diferencias que el servidor normaliza (espacios, mayúsculas, escalas)
   y debe cambiar cuando cambia algo que afecta la venta. numeroComprobante se excluye a propósito. */
@DisplayName("Huella de idempotencia de la venta")
class HuellaSolicitudTest {

    private static final LocalDate FECHA = LocalDate.of(2026, 8, 15);

    private static VentaRequest pedido(String numero, String descripcion, String codigo, String unidad,
                                       String cantidad, String precio) {
        return new VentaRequest("20555666777", numero, null, FECHA,
                List.of(new VentaRequest.Item(1L, codigo, descripcion, unidad,
                        new BigDecimal(cantidad), new BigDecimal(precio))),
                FormaPago.CONTADO, null, null, null);
    }

    @Test
    @DisplayName("el número de comprobante no cambia la huella porque el servidor lo ignora")
    void numeroComprobanteSeIgnora() {
        assertEquals(HuellaSolicitud.calcular(pedido("F001-1", "Papel A4", "PAP-01", "NIU", "2", "10.00")),
                HuellaSolicitud.calcular(pedido("F001-999", "Papel A4", "PAP-01", "NIU", "2", "10.00")));
    }

    @Test
    @DisplayName("espacios, mayúsculas y escalas equivalentes producen la misma huella")
    void normalizaElCuerpo() {
        assertEquals(
                HuellaSolicitud.calcular(pedido("F001-1", "  Papel A4  ", "pap-01", "niu", "2.0", "10")),
                HuellaSolicitud.calcular(pedido("F001-2", "Papel A4", "PAP-01", "NIU", "2.000", "10.00")));
    }

    @Test
    @DisplayName("cambiar una cantidad cambia la huella")
    void cambiaConElDetalle() {
        assertNotEquals(
                HuellaSolicitud.calcular(pedido("F001-1", "Papel A4", "PAP-01", "NIU", "2", "10.00")),
                HuellaSolicitud.calcular(pedido("F001-1", "Papel A4", "PAP-01", "NIU", "3", "10.00")));
    }

    @Test
    @DisplayName("con líneas, montoSinIgv se ignora igual que al registrar la venta")
    void montoSeIgnoraSiHayItems() {
        VentaRequest uno = new VentaRequest("20555666777", null, new BigDecimal("100.00"), FECHA,
                List.of(new VentaRequest.Item(1L, "PAP-01", "Papel A4", "NIU",
                        new BigDecimal("2"), new BigDecimal("10.00"))), null, null, null);
        VentaRequest otro = new VentaRequest("20555666777", null, new BigDecimal("999.00"), FECHA,
                List.of(new VentaRequest.Item(1L, "PAP-01", "Papel A4", "NIU",
                        new BigDecimal("2"), new BigDecimal("10.00"))), null, null, null);

        assertEquals(HuellaSolicitud.calcular(uno), HuellaSolicitud.calcular(otro));
    }

    @Test
    @DisplayName("las cuotas solo influyen en una venta al crédito")
    void cuotasSoloAlCredito() {
        VentaRequest contadoUno = new VentaRequest("20555666777", null, null, FECHA,
                List.of(new VentaRequest.Item(1L, "PAP-01", "Papel A4", "NIU",
                        new BigDecimal("1"), new BigDecimal("100.00"))),
                FormaPago.CONTADO, List.of(new VentaRequest.Cuota(FECHA.plusDays(30), new BigDecimal("118.00"))), null);
        VentaRequest contadoOtro = new VentaRequest("20555666777", null, null, FECHA,
                List.of(new VentaRequest.Item(1L, "PAP-01", "Papel A4", "NIU",
                        new BigDecimal("1"), new BigDecimal("100.00"))),
                FormaPago.CONTADO, null, null);
        assertEquals(HuellaSolicitud.calcular(contadoUno), HuellaSolicitud.calcular(contadoOtro));

        VentaRequest creditoUno = new VentaRequest("20555666777", null, null, FECHA,
                List.of(new VentaRequest.Item(1L, "PAP-01", "Papel A4", "NIU",
                        new BigDecimal("1"), new BigDecimal("100.00"))),
                FormaPago.CREDITO, List.of(new VentaRequest.Cuota(FECHA.plusDays(30), new BigDecimal("118.00"))), null);
        VentaRequest creditoOtro = new VentaRequest("20555666777", null, null, FECHA,
                List.of(new VentaRequest.Item(1L, "PAP-01", "Papel A4", "NIU",
                        new BigDecimal("1"), new BigDecimal("100.00"))),
                FormaPago.CREDITO, List.of(new VentaRequest.Cuota(FECHA.plusDays(60), new BigDecimal("118.00"))), null);
        assertNotEquals(HuellaSolicitud.calcular(creditoUno), HuellaSolicitud.calcular(creditoOtro));
    }

    @Test
    @DisplayName("la huella es un SHA-256 en hexadecimal")
    void formatoSha256() {
        String huella = HuellaSolicitud.calcular(pedido("F001-1", "Papel A4", "PAP-01", "NIU", "2", "10.00"));
        assertEquals(64, huella.length());
        assertTrue(huella.matches("[0-9a-f]{64}"), huella);
    }
}
