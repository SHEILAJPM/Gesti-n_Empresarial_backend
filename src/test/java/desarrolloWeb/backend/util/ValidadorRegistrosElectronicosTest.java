package desarrolloWeb.backend.util;

import desarrolloWeb.backend.entity.EstadoBaja;
import desarrolloWeb.backend.entity.EstadoSunat;
import desarrolloWeb.backend.util.ValidadorRegistrosElectronicos.RegistroCompra;
import desarrolloWeb.backend.util.ValidadorRegistrosElectronicos.RegistroVenta;
import desarrolloWeb.backend.util.ValidadorRegistrosElectronicos.Resultado;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ValidadorRegistrosElectronicos")
class ValidadorRegistrosElectronicosTest {

    private static final LocalDate FECHA = LocalDate.of(2026, 3, 15);
    private final ValidadorRegistrosElectronicos validador = new ValidadorRegistrosElectronicos();

    @Test
    @DisplayName("detecta comprobantes sin aceptar por SUNAT y bajas pendientes")
    void detectaSinAceptarYBajaPendiente() {
        List<RegistroVenta> ventas = List.of(
                new RegistroVenta(1L, "VENTA", "01", "F001-1", FECHA, "20555666777",
                        false, EstadoSunat.ERROR, EstadoBaja.NO_REQUERIDA,
                        new BigDecimal("100.00"), new BigDecimal("18.00"), new BigDecimal("118.00")),
                new RegistroVenta(2L, "VENTA", "01", "F001-2", FECHA, "20555666777",
                        true, EstadoSunat.ACEPTADO, EstadoBaja.PENDIENTE,
                        new BigDecimal("100.00"), new BigDecimal("18.00"), new BigDecimal("118.00"))
        );

        Resultado resultado = validador.validarVentas(ventas, false);

        assertFalse(resultado.valido());
        assertEquals(1, resultado.errores().size());
        assertEquals("COMPROBANTE_SIN_ACEPTAR", resultado.errores().getFirst().codigo());
        assertEquals(1, resultado.advertencias().size());
        assertEquals("BAJA_PENDIENTE", resultado.advertencias().getFirst().codigo());
    }

    @Test
    @DisplayName("detecta comprobantes duplicados normalizando ceros del correlativo")
    void detectaDuplicados() {
        List<RegistroVenta> ventas = List.of(
                new RegistroVenta(1L, "VENTA", "01", "F001-1", FECHA, "20555666777",
                        false, EstadoSunat.ACEPTADO, EstadoBaja.NO_REQUERIDA,
                        new BigDecimal("100.00"), new BigDecimal("18.00"), new BigDecimal("118.00")),
                new RegistroVenta(2L, "VENTA", "01", "F001-00000001", FECHA, "20555666777",
                        false, EstadoSunat.ACEPTADO, EstadoBaja.NO_REQUERIDA,
                        new BigDecimal("100.00"), new BigDecimal("18.00"), new BigDecimal("118.00"))
        );

        Resultado resultado = validador.validarVentas(ventas, false);

        assertFalse(resultado.valido());
        assertTrue(resultado.errores().stream().anyMatch(e -> "COMPROBANTE_DUPLICADO".equals(e.codigo())));
    }

    @Test
    @DisplayName("detecta proveedores sin RUC válido, compras duplicadas y descuadres")
    void detectaErroresEnCompras() {
        List<RegistroCompra> compras = List.of(
                new RegistroCompra(10L, "F001-1", FECHA, "99123456789", "Proveedor Raro",
                        new BigDecimal("100.00"), new BigDecimal("18.00"), new BigDecimal("118.00")),
                new RegistroCompra(11L, "F001-1", FECHA, "20123456789", "ACME SAC",
                        new BigDecimal("100.00"), new BigDecimal("18.00"), new BigDecimal("125.00")),
                new RegistroCompra(12L, "F001-01", FECHA, "20123456789", "ACME SAC",
                        new BigDecimal("100.00"), new BigDecimal("18.00"), new BigDecimal("118.00"))
        );

        Resultado resultado = validador.validarCompras(compras, false);

        assertFalse(resultado.valido());
        assertAll(
                () -> assertTrue(resultado.errores().stream().anyMatch(e -> "PROVEEDOR_RUC_INVALIDO".equals(e.codigo()))),
                () -> assertTrue(resultado.errores().stream().anyMatch(e -> "DESCUADRE_MONTO".equals(e.codigo()))),
                () -> assertTrue(resultado.errores().stream().anyMatch(e -> "COMPRA_DUPLICADA".equals(e.codigo())))
        );
    }

    @Test
    @DisplayName("bloquea exportación si el periodo tributario está cerrado")
    void detectaPeriodoCerrado() {
        Resultado resultado = validador.validarVentas(List.of(), true);

        assertFalse(resultado.valido());
        assertEquals("PERIODO_CERRADO", resultado.errores().getFirst().codigo());
    }
}
