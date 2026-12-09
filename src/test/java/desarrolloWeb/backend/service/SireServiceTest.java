package desarrolloWeb.backend.service;

import desarrolloWeb.backend.config.FacturacionProperties;
import desarrolloWeb.backend.dto.SireDtos.ConciliarPropuestaRequest;
import desarrolloWeb.backend.dto.SireDtos.ImportarPropuestaRequest;
import desarrolloWeb.backend.dto.SireDtos.PeriodoTributarioResponse;
import desarrolloWeb.backend.dto.SireDtos.SirePropuestaResponse;
import desarrolloWeb.backend.dto.SireDtos.ValidacionPeriodoResponse;
import desarrolloWeb.backend.entity.Cliente;
import desarrolloWeb.backend.entity.Compra;
import desarrolloWeb.backend.entity.EstadoSunat;
import desarrolloWeb.backend.entity.EstadoVenta;
import desarrolloWeb.backend.entity.PeriodoTributario;
import desarrolloWeb.backend.entity.PeriodoTributario.Estado;
import desarrolloWeb.backend.entity.Proveedor;
import desarrolloWeb.backend.entity.SirePropuesta;
import desarrolloWeb.backend.entity.SirePropuesta.Registro;
import desarrolloWeb.backend.entity.SirePropuestaItem.ResultadoCruce;
import desarrolloWeb.backend.entity.TipoComprobante;
import desarrolloWeb.backend.entity.TipoDocumento;
import desarrolloWeb.backend.entity.Venta;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.CompraRepository;
import desarrolloWeb.backend.repository.NotaRepository;
import desarrolloWeb.backend.repository.PeriodoTributarioRepository;
import desarrolloWeb.backend.repository.SirePropuestaRepository;
import desarrolloWeb.backend.repository.VentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SireService")
class SireServiceTest {

    private static final LocalDate FECHA = LocalDate.of(2026, 3, 15);
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-03-31T15:00:00Z"), ZoneId.of("America/Lima"));

    @Mock private VentaRepository ventaRepository;
    @Mock private NotaRepository notaRepository;
    @Mock private CompraRepository compraRepository;
    @Mock private PeriodoTributarioRepository periodoRepository;
    @Mock private SirePropuestaRepository propuestaRepository;
    @Mock private ParametroNormativoService parametroService;

    private SireService sireService;
    private Cliente cliente;
    private Proveedor proveedor;

    @BeforeEach
    void setUp() {
        FacturacionProperties props = new FacturacionProperties("simulador",
                new FacturacionProperties.Apisunat(null, null, null),
                new FacturacionProperties.Emisor("20000000001", "PRINCIPE S.A.C.", null, null, "150101"));
        sireService = new SireService(ventaRepository, notaRepository, compraRepository,
                periodoRepository, propuestaRepository, parametroService, props, RELOJ);

        cliente = new Cliente("20555666777", "Comercial Lima S.A.C.", TipoDocumento.RUC);
        cliente.setId(1L);
        proveedor = new Proveedor("20123456789", "Distribuidora ACME S.A.C.", null);
        proveedor.setId(2L);

        lenient().when(parametroService.esSireObligatorio(2026, 3)).thenReturn(true);
        lenient().when(notaRepository.listarConVenta()).thenReturn(List.of());
        lenient().when(propuestaRepository.save(any(SirePropuesta.class))).thenAnswer(inv -> {
            SirePropuesta p = inv.getArgument(0);
            if (p.getId() == null) p.setId(10L);
            return p;
        });
    }

    @Test
    @DisplayName("validarPeriodo detecta comprobantes sin aceptar por SUNAT y RUC inválido de proveedor")
    void validarPeriodoDetectaErrores() {
        Venta sinAceptar = venta(1L, "F001-1", EstadoSunat.ERROR, "100.00", "18.00", "118.00");
        Compra rucMalo = new Compra();
        rucMalo.setId(5L);
        rucMalo.setProveedor(new Proveedor("99123456789", "Informal SAC", null));
        rucMalo.setNumeroComprobante("F001-9");
        rucMalo.setFecha(FECHA);
        rucMalo.setMontoSinIgv(new BigDecimal("100.00"));
        rucMalo.setIgv(new BigDecimal("18.00"));
        rucMalo.setMontoTotal(new BigDecimal("118.00"));

        when(ventaRepository.buscarConClientePorPeriodo(any(), any())).thenReturn(List.of(sinAceptar));
        when(compraRepository.buscarConProveedorPorPeriodo(any(), any())).thenReturn(List.of(rucMalo));

        ValidacionPeriodoResponse res = sireService.validarPeriodo(2026, 3);

        assertFalse(res.validoVentas());
        assertFalse(res.validoCompras());
        assertTrue(res.errores().stream().anyMatch(e -> "COMPROBANTE_SIN_ACEPTAR".equals(e.codigo())));
        assertTrue(res.errores().stream().anyMatch(e -> "PROVEEDOR_RUC_INVALIDO".equals(e.codigo())));
    }

    @Test
    @DisplayName("importarYComparar reporta diferencias y exige confirmación con observación para conciliar")
    void conciliacionSireConDiferencias() {
        Venta v1 = venta(1L, "F001-1", EstadoSunat.ACEPTADO, "100.00", "18.00", "118.00");
        Venta v2 = venta(2L, "F001-2", EstadoSunat.ACEPTADO, "200.00", "36.00", "236.00");
        when(ventaRepository.buscarConClientePorPeriodo(any(), any())).thenReturn(List.of(v1, v2));
        when(periodoRepository.findByAnioAndMes(2026, 3)).thenReturn(Optional.empty());

        String contenido = "01|F001|1|2026-03-15|6|20555666777|Comercial Lima S.A.C.|100.00|18.00|118.00|ACTIVO\n"
                + "01|F001|2|2026-03-15|6|20555666777|Comercial Lima S.A.C.|250.00|45.00|295.00|ACTIVO\n";

        SirePropuestaResponse resp = sireService.importarYComparar(
                new ImportarPropuestaRequest(2026, 3, Registro.RVIE, contenido), "contabilidad1");

        assertEquals(1, resp.cantidadDiferencias());
        assertEquals(ResultadoCruce.COINCIDE, resp.items().get(0).resultadoCruce());
        assertEquals(ResultadoCruce.DIFERENCIA_MONTO, resp.items().get(1).resultadoCruce());

        SirePropuesta guardada = new SirePropuesta();
        guardada.setId(10L);
        guardada.setAnio(2026);
        guardada.setMes(3);
        guardada.setRegistro(Registro.RVIE);
        guardada.setCantidadDiferencias(1);
        when(propuestaRepository.buscarConItems(10L)).thenReturn(Optional.of(guardada));

        PeriodoTributario periodo = new PeriodoTributario();
        periodo.setAnio(2026);
        periodo.setMes(3);
        when(periodoRepository.save(any(PeriodoTributario.class))).thenReturn(periodo);

        assertThrows(ReglaNegocioException.class,
                () -> sireService.conciliar(10L, new ConciliarPropuestaRequest(false, null), "contabilidad1"));

        SirePropuestaResponse conciliada = sireService.conciliar(10L,
                new ConciliarPropuestaRequest(true, "Diferencia corregida vía reemplazo en portal SOL"), "contabilidad1");

        assertEquals(SirePropuesta.Estado.CONCILIADA, conciliada.estado());
        assertTrue(periodo.isRvieConciliado());
        assertEquals(Estado.ABIERTO, periodo.getEstado());
    }

    @Test
    @DisplayName("conciliar RVIE y RCE marca el periodo como CONCILIADO y permite cerrarlo")
    void conciliarAmbosYcerrarPeriodo() {
        PeriodoTributario periodo = new PeriodoTributario();
        periodo.setAnio(2026);
        periodo.setMes(3);
        periodo.setRvieConciliado(true);
        when(periodoRepository.findByAnioAndMes(2026, 3)).thenReturn(Optional.of(periodo));

        SirePropuesta rce = new SirePropuesta();
        rce.setId(20L);
        rce.setAnio(2026);
        rce.setMes(3);
        rce.setRegistro(Registro.RCE);
        rce.setCantidadDiferencias(0);
        when(propuestaRepository.buscarConItems(20L)).thenReturn(Optional.of(rce));

        sireService.conciliar(20L, new ConciliarPropuestaRequest(false, null), "contabilidad1");

        assertTrue(periodo.isRceConciliado());
        assertEquals(Estado.CONCILIADO, periodo.getEstado());

        when(ventaRepository.buscarConClientePorPeriodo(any(), any())).thenReturn(List.of());
        when(compraRepository.buscarConProveedorPorPeriodo(any(), any())).thenReturn(List.of());

        PeriodoTributarioResponse cerrado = sireService.cerrarPeriodo(2026, 3, "Cierre mensual", "contabilidad1");
        assertEquals(Estado.CERRADO, cerrado.estado());
        assertEquals("contabilidad1", cerrado.cerradoPor());
    }

    @Test
    @DisplayName("exportarReemplazoZip genera el ZIP oficial si pasa validaciones y bloquea si hay comprobantes sin aceptar")
    void exportarReemplazoZip() throws Exception {
        Venta valida = venta(1L, "F001-1", EstadoSunat.ACEPTADO, "100.00", "18.00", "118.00");
        when(ventaRepository.buscarConClientePorPeriodo(any(), any())).thenReturn(List.of(valida));

        var zip = sireService.exportarReemplazoZip(2026, 3, Registro.RVIE);
        assertEquals("LE200000000012026030014040002111200.zip", zip.nombre());

        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zip.contenido()))) {
            var entry = zis.getNextEntry();
            assertNotNull(entry);
            assertEquals("LE200000000012026030014040002111200.txt", entry.getName());
        }

        Venta sinAceptar = venta(2L, "F001-2", EstadoSunat.PENDIENTE, "100.00", "18.00", "118.00");
        when(ventaRepository.buscarConClientePorPeriodo(any(), any())).thenReturn(List.of(sinAceptar));
        assertThrows(ReglaNegocioException.class, () -> sireService.exportarReemplazoZip(2026, 3, Registro.RVIE));
    }

    private Venta venta(Long id, String numero, EstadoSunat sunatEstado, String base, String igv, String total) {
        Venta v = new Venta();
        v.setId(id);
        v.setCliente(cliente);
        v.setTipoComprobante(TipoComprobante.FACTURA);
        v.setNumeroComprobante(numero);
        v.setFecha(FECHA);
        v.setMontoSinIgv(new BigDecimal(base));
        v.setIgv(new BigDecimal(igv));
        v.setMontoTotal(new BigDecimal(total));
        v.setTasaAplicada(new BigDecimal("0.1800"));
        v.setEstado(EstadoVenta.EMITIDA);
        v.getSunat().setEstado(sunatEstado);
        return v;
    }
}
