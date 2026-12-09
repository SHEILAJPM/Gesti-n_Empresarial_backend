package desarrolloWeb.backend.util;

import desarrolloWeb.backend.entity.SirePropuesta.Registro;
import desarrolloWeb.backend.entity.SirePropuestaItem.EstadoComprobante;
import desarrolloWeb.backend.entity.SirePropuestaItem.ResultadoCruce;
import desarrolloWeb.backend.util.ConciliadorSire.LineaSire;
import desarrolloWeb.backend.util.ConciliadorSire.ResultadoCruceGlobal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ConciliadorSire")
class ConciliadorSireTest {

    private static final LocalDate FECHA = LocalDate.of(2026, 3, 10);

    @Test
    @DisplayName("cruza RVIE detectando coincidencias, diferencias de monto, estado, solo propuesta y solo sistema")
    void cruceRvieConDiferencias() {
        List<LineaSire> propuesta = List.of(
                linea("01", "F001", "00000001", "20555666777", "100.00", "18.00", "118.00", EstadoComprobante.ACTIVO),
                linea("01", "F001", "2", "20555666777", "200.00", "36.00", "236.00", EstadoComprobante.ACTIVO),
                linea("03", "B001", "1", "10203040", "50.00", "9.00", "59.00", EstadoComprobante.ANULADO),
                linea("01", "F001", "9", "20111222333", "300.00", "54.00", "354.00", EstadoComprobante.ACTIVO)
        );
        List<LineaSire> sistema = List.of(
                linea("01", "F001", "1", "20555666777", "100.00", "18.00", "118.00", EstadoComprobante.ACTIVO),
                linea("01", "F001", "2", "20555666777", "210.00", "37.80", "247.80", EstadoComprobante.ACTIVO),
                linea("03", "B001", "1", "10203040", "50.00", "9.00", "59.00", EstadoComprobante.ACTIVO),
                linea("07", "FC01", "1", "20555666777", "40.00", "7.20", "47.20", EstadoComprobante.ACTIVO)
        );

        ResultadoCruceGlobal cruce = ConciliadorSire.cruzar(Registro.RVIE, propuesta, sistema);

        assertAll(
                () -> assertEquals(4, cruce.cantidadPropuesta()),
                () -> assertEquals(4, cruce.cantidadSistema()),
                () -> assertEquals(1, cruce.coincidencias()),
                () -> assertEquals(4, cruce.diferencias()),
                () -> assertEquals(new BigDecimal("708.00"), cruce.totalPropuesta()),
                () -> assertEquals(new BigDecimal("377.60"), cruce.totalSistema()),
                () -> assertEquals(ResultadoCruce.COINCIDE, cruce.items().get(0).resultado()),
                () -> assertEquals(ResultadoCruce.DIFERENCIA_MONTO, cruce.items().get(1).resultado()),
                () -> assertEquals(ResultadoCruce.DIFERENCIA_ESTADO, cruce.items().get(2).resultado()),
                () -> assertEquals(ResultadoCruce.SOLO_PROPUESTA, cruce.items().get(3).resultado()),
                () -> assertEquals(ResultadoCruce.SOLO_SISTEMA, cruce.items().get(4).resultado())
        );
    }

    @Test
    @DisplayName("en RCE distingue comprobantes con igual serie-número pero distinto proveedor")
    void cruceRceUsaRucProveedorEnLaClave() {
        List<LineaSire> propuesta = List.of(
                linea("01", "F001", "1", "20123456789", "100.00", "18.00", "118.00", EstadoComprobante.ACTIVO),
                linea("01", "F001", "1", "20987654321", "200.00", "36.00", "236.00", EstadoComprobante.ACTIVO)
        );
        List<LineaSire> sistema = List.of(
                linea("01", "F001", "1", "20123456789", "100.00", "18.00", "118.00", EstadoComprobante.ACTIVO),
                linea("01", "F001", "1", "20987654321", "200.00", "36.00", "236.00", EstadoComprobante.ACTIVO)
        );

        ResultadoCruceGlobal cruce = ConciliadorSire.cruzar(Registro.RCE, propuesta, sistema);

        assertEquals(2, cruce.coincidencias());
        assertEquals(0, cruce.diferencias());
    }

    @Test
    @DisplayName("parsea archivo de propuesta separado por pipes y genera nombre y TXT oficial de reemplazo")
    void parseaYGeneraReemplazo() {
        String txt = "tipo|serie|numero|fecha|tipoDoc|documento|razonSocial|base|igv|total|estado\n"
                + "01|F001|15|2026-03-10|6|20555666777|Comercial Lima S.A.C.|100.00|18.00|118.00|ACTIVO\n";

        List<LineaSire> lineas = ConciliadorSire.parsearPropuesta(txt);
        assertEquals(1, lineas.size());
        assertEquals("F001", lineas.getFirst().serie());

        String nombre = ConciliadorSire.nombreArchivoReemplazo("20000000001", 2026, 3, Registro.RVIE, true);
        assertEquals("LE200000000012026030014040002111200.txt", nombre);

        byte[] bytes = ConciliadorSire.generarTxtReemplazo("20000000001", "PRINCIPE S.A.C.", 2026, 3, Registro.RVIE, lineas);
        String generado = new String(bytes, StandardCharsets.ISO_8859_1);
        assertTrue(generado.contains("20000000001|PRINCIPE S.A.C.|202603|"));
        assertTrue(generado.contains("|01|F001|15||6|20555666777|"));
    }

    private static LineaSire linea(String tipo, String serie, String numero, String doc,
                                   String base, String igv, String total, EstadoComprobante estado) {
        return new LineaSire(tipo, serie, numero, FECHA, doc.length() == 11 ? "6" : "1", doc,
                "Empresa SAC", new BigDecimal(base), new BigDecimal(igv), BigDecimal.ZERO,
                new BigDecimal(total), "PEN", estado, "VENTA", 1L);
    }
}
