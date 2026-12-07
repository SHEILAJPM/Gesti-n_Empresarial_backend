package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.TicketPromedioResponse;
import desarrolloWeb.backend.dto.VentaRequest;
import desarrolloWeb.backend.dto.VentaResponse;
import desarrolloWeb.backend.dto.VentasPorComprobante;
import desarrolloWeb.backend.entity.Cliente;
import desarrolloWeb.backend.entity.EstadoVenta;
import desarrolloWeb.backend.entity.MovimientoStock;
import desarrolloWeb.backend.entity.TipoComprobante;
import desarrolloWeb.backend.entity.TipoDocumento;
import desarrolloWeb.backend.entity.TipoSerie;
import desarrolloWeb.backend.entity.Venta;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.ClienteRepository;
import desarrolloWeb.backend.repository.VentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("VentaService")
class VentaServiceTest {

    private static final LocalDate FECHA = LocalDate.of(2026, 8, 15);
    private static final LocalDate DESDE = LocalDate.of(2026, 8, 1);
    private static final LocalDate HASTA = LocalDate.of(2026, 8, 31);

    @Mock
    private VentaRepository ventaRepository;
    @Mock
    private ClienteRepository clienteRepository;
    @Mock
    private ConfiguracionTributariaService configuracionService;

    @Mock
    private FacturacionService facturacionService;

    @Mock
    private desarrolloWeb.backend.repository.ProductoRepository productoRepository;

    @Mock
    private InventarioService inventarioService;

    @Mock
    private CorrelativoService correlativoService;

    @Mock
    private IdempotenciaService idempotenciaService;

    @InjectMocks
    private VentaService ventaService;

    private void prepararFactura(String numero) {
        when(clienteRepository.findByDocumento("20555666777")).thenReturn(Optional.of(clienteRuc));
        when(correlativoService.siguiente(TipoSerie.FACTURA)).thenReturn(numero);
        when(configuracionService.obtenerTasaVigente("IGV")).thenReturn(new BigDecimal("0.1800"));
        org.mockito.Mockito.lenient().when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static VentaRequest.Item item(String descripcion, String unidad, String cantidad, String precio) {
        return new VentaRequest.Item(null, null, descripcion, unidad, new BigDecimal(cantidad), new BigDecimal(precio));
    }

    @Test
    @DisplayName("una factura con varias líneas suma cada cantidad × precio y calcula el IGV")
    void facturaConDetalle() {
        prepararFactura("F001-5");
        VentaRequest pedido = new VentaRequest("20555666777", "F001-5", null, FECHA,
                List.of(item("Laptop Lenovo 14\"", "NIU", "2", "1500.00"), item("Instalación de software", "ZZ", "1", "120.50")),
                null, null, "Entrega en tienda");

        VentaResponse venta = ventaService.registrar(pedido);

        assertEquals(new BigDecimal("3120.50"), venta.montoSinIgv());
        assertEquals(new BigDecimal("561.69"), venta.igv());
        assertEquals(new BigDecimal("3682.19"), venta.montoTotal());
        assertEquals("F001-5", venta.numeroComprobante());
        assertEquals(2, venta.items().size());
        assertEquals(new BigDecimal("3000.00"), venta.items().get(0).valorVenta());
        assertEquals(new BigDecimal("540.00"), venta.items().get(0).igv());
        assertEquals("ZZ", venta.items().get(1).unidad());
        assertEquals("Entrega en tienda", venta.observaciones());
        assertEquals(desarrolloWeb.backend.entity.FormaPago.CONTADO, venta.formaPago());
    }

    @Test
    @DisplayName("al crédito las cuotas deben vencer después de la emisión y sumar el total")
    void facturaAlCredito() {
        prepararFactura("F001-6");
        List<VentaRequest.Item> items = List.of(item("Mercadería", "NIU", "10", "100.00")); // total 1180.00

        VentaRequest malSumado = new VentaRequest("20555666777", "F001-6", null, FECHA, items,
                desarrolloWeb.backend.entity.FormaPago.CREDITO,
                List.of(new VentaRequest.Cuota(FECHA.plusDays(30), new BigDecimal("500.00"))), null);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> ventaService.registrar(malSumado));
        assertTrue(error.getMessage().contains("deben sumar el total de S/ 1180.00"), error.getMessage());

        VentaRequest bien = new VentaRequest("20555666777", "F001-6", null, FECHA, items,
                desarrolloWeb.backend.entity.FormaPago.CREDITO,
                List.of(new VentaRequest.Cuota(FECHA.plusDays(30), new BigDecimal("590.00")),
                        new VentaRequest.Cuota(FECHA.plusDays(60), new BigDecimal("590.00"))), null);
        VentaResponse venta = ventaService.registrar(bien);
        assertEquals(2, venta.cuotas().size());
        assertEquals(2, venta.cuotas().get(1).numero());
    }

    @Test
    @DisplayName("una cuota que vence el mismo día de la emisión no es válida")
    void cuotaSinPlazo() {
        prepararFactura("F001-7");
        VentaRequest pedido = new VentaRequest("20555666777", "F001-7", null, FECHA,
                List.of(item("Mercadería", "NIU", "1", "100.00")), desarrolloWeb.backend.entity.FormaPago.CREDITO,
                List.of(new VentaRequest.Cuota(FECHA, new BigDecimal("118.00"))), null);

        assertThrows(IllegalArgumentException.class, () -> ventaService.registrar(pedido));
    }

    @Test
    @DisplayName("sin líneas ni monto no se puede emitir")
    void sinDetalleNiMonto() {
        when(clienteRepository.findByDocumento("20555666777")).thenReturn(Optional.of(clienteRuc));
        when(configuracionService.obtenerTasaVigente("IGV")).thenReturn(new BigDecimal("0.1800"));

        assertThrows(IllegalArgumentException.class, () -> ventaService.registrar(
                new VentaRequest("20555666777", "F001-8", null, FECHA, List.of(), null, null, null)));
    }

    @Test
    @DisplayName("una unidad que no está en el catálogo de SUNAT se rechaza")
    void unidadInvalida() {
        when(clienteRepository.findByDocumento("20555666777")).thenReturn(Optional.of(clienteRuc));
        when(configuracionService.obtenerTasaVigente("IGV")).thenReturn(new BigDecimal("0.1800"));

        assertThrows(IllegalArgumentException.class, () -> ventaService.registrar(new VentaRequest("20555666777",
                "F001-9", null, FECHA, List.of(item("Algo", "XYZ", "1", "10.00")), null, null, null)));
    }

    @Test
    @DisplayName("las boletas no se emiten al crédito")
    void boletaAlCredito() {
        when(clienteRepository.findByDocumento("10203040")).thenReturn(Optional.of(clienteDni));
        when(correlativoService.siguiente(TipoSerie.BOLETA)).thenReturn("B001-9");
        when(configuracionService.obtenerTasaVigente("IGV")).thenReturn(new BigDecimal("0.1800"));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> ventaService.registrar(
                new VentaRequest("10203040", "B001-9", null, FECHA, List.of(item("Algo", "NIU", "1", "10.00")),
                        desarrolloWeb.backend.entity.FormaPago.CREDITO,
                        List.of(new VentaRequest.Cuota(FECHA.plusDays(10), new BigDecimal("11.80"))), null)));
        assertTrue(error.getMessage().contains("factura"));
    }

    private Cliente clienteDni;
    private Cliente clienteRuc;

    @BeforeEach
    void setUp() {
        clienteDni = new Cliente("10203040", "Carlos Mendoza", TipoDocumento.DNI);
        clienteDni.setId(1L);
        clienteRuc = new Cliente("20555666777", "Comercial Lima S.A.C.", TipoDocumento.RUC);
        clienteRuc.setId(2L);
    }

    @Test
    @DisplayName("un cliente con DNI recibe BOLETA y S/ 300.00 genera IGV 54.00")
    void registrarBoletaParaDni() {
        when(clienteRepository.findByDocumento("10203040")).thenReturn(Optional.of(clienteDni));
        when(correlativoService.siguiente(TipoSerie.BOLETA)).thenReturn("B001-1");
        when(configuracionService.obtenerTasaVigente("IGV")).thenReturn(new BigDecimal("0.1800"));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> {
            Venta venta = inv.getArgument(0);
            venta.setId(7L);
            return venta;
        });

        VentaResponse respuesta = ventaService.registrar(
                new VentaRequest("10203040", "B001-1", new BigDecimal("300.00"), FECHA));

        assertAll(
                () -> assertEquals(TipoComprobante.BOLETA, respuesta.tipoComprobante()),
                () -> assertEquals("B001-1", respuesta.numeroComprobante()),
                () -> assertEquals(new BigDecimal("54.00"), respuesta.igv()),
                () -> assertEquals(new BigDecimal("354.00"), respuesta.montoTotal()),
                () -> assertEquals(EstadoVenta.EMITIDA, respuesta.estado()),
                () -> assertEquals(1L, respuesta.clienteId())
        );
    }

    @Test
    @DisplayName("el número enviado se ignora: el tipo y el correlativo los decide el servidor")
    void ignoraNumeroEnviadoPorElCliente() {
        prepararFactura("F001-10");

        VentaResponse respuesta = ventaService.registrar(
                new VentaRequest("20555666777", "B001-999", BigDecimal.TEN, FECHA));

        assertAll(
                () -> assertEquals(TipoComprobante.FACTURA, respuesta.tipoComprobante()),
                () -> assertEquals("F001-10", respuesta.numeroComprobante())
        );
    }

    @Test
    @DisplayName("un cliente inexistente lanza 404")
    void clienteInexistente() {
        when(clienteRepository.findByDocumento("99999999")).thenReturn(Optional.empty());

        RecursoNoEncontradoException error = assertThrows(RecursoNoEncontradoException.class,
                () -> ventaService.registrar(new VentaRequest("99999999", "B001-1", BigDecimal.TEN, FECHA)));

        assertEquals("No existe un cliente con documento 99999999", error.getMessage());
    }

    @Test
    @DisplayName("el stock se descuenta antes de enviar el comprobante a SUNAT")
    void descuentaStockAntesDeEnviar() {
        prepararFactura("F001-8");
        VentaRequest pedido = new VentaRequest("20555666777", "F001-8", null, FECHA,
                List.of(item("Mercadería", "NIU", "3", "100.00")), null, null, null);

        ventaService.registrar(pedido);

        InOrder orden = inOrder(inventarioService, facturacionService);
        orden.verify(inventarioService).registrarVenta(any(Venta.class));
        orden.verify(facturacionService).emitir(any(Venta.class));
    }

    @Test
    @DisplayName("si falta stock la venta no se emite ni se envía a SUNAT")
    void sinStockNoSeEnvia() {
        prepararFactura("F001-9");
        doThrow(new ReglaNegocioException("No hay stock suficiente")).when(inventarioService).registrarVenta(any(Venta.class));
        VentaRequest pedido = new VentaRequest("20555666777", "F001-9", null, FECHA,
                List.of(item("Mercadería", "NIU", "3", "100.00")), null, null, null);

        assertThrows(ReglaNegocioException.class, () -> ventaService.registrar(pedido));
        verify(facturacionService, never()).emitir(any(Venta.class));
    }

    @Test
    @DisplayName("anular cambia el estado a ANULADA sin llamar a save")
    void anularVentaEmitida() {
        Venta venta = venta(EstadoVenta.EMITIDA);
        when(ventaRepository.findById(7L)).thenReturn(Optional.of(venta));

        VentaResponse respuesta = ventaService.anular(7L);

        assertEquals(EstadoVenta.ANULADA, respuesta.estado());
        verify(ventaRepository, never()).save(any());
        // La mercadería vuelve al almacén
        verify(inventarioService).devolverVenta(venta, MovimientoStock.Motivo.ANULACION_VENTA, venta.getNumeroComprobante() + " anulada");
        // Y se intenta la comunicación de baja (si SUNAT había aceptado el comprobante)
        verify(facturacionService).anular(venta, "Anulación de la operación");
    }

    @Test
    @DisplayName("anular dos veces la misma venta lanza 409")
    void anularDosVeces() {
        when(ventaRepository.findById(7L)).thenReturn(Optional.of(venta(EstadoVenta.ANULADA)));

        ReglaNegocioException error = assertThrows(ReglaNegocioException.class, () -> ventaService.anular(7L));

        assertEquals("La venta B001-1 ya está anulada", error.getMessage());
    }

    @Test
    @DisplayName("el ticket promedio divide SUM/COUNT con BigDecimal y redondea a 2 decimales")
    void ticketPromedio() {
        when(ventaRepository.resumirMontoSinIgv(EstadoVenta.EMITIDA, DESDE, HASTA))
                .thenReturn(resumen(new BigDecimal("700.00"), 3L));

        TicketPromedioResponse respuesta = ventaService.calcularTicketPromedio(DESDE, HASTA);

        assertEquals(new BigDecimal("233.33"), respuesta.ticketPromedio());
    }

    @Test
    @DisplayName("sin ventas en el periodo el ticket promedio es 0.00")
    void ticketPromedioSinVentas() {
        when(ventaRepository.resumirMontoSinIgv(EstadoVenta.EMITIDA, DESDE, HASTA))
                .thenReturn(resumen(null, 0L));

        assertEquals(new BigDecimal("0.00"), ventaService.calcularTicketPromedio(DESDE, HASTA).ticketPromedio());
    }

    private static VentaRepository.ResumenMonto resumen(BigDecimal total, Long cantidad) {
        return new VentaRepository.ResumenMonto() {
            @Override
            public BigDecimal getTotal() {
                return total;
            }

            @Override
            public Long getCantidad() {
                return cantidad;
            }
        };
    }

    @Test
    @DisplayName("el reporte cuenta ventas EMITIDAS por cada tipo de comprobante")
    void reportePorComprobante() {
        when(ventaRepository.contarPorTipoComprobante(TipoComprobante.FACTURA, EstadoVenta.EMITIDA)).thenReturn(2L);
        when(ventaRepository.contarPorTipoComprobante(TipoComprobante.BOLETA, EstadoVenta.EMITIDA)).thenReturn(3L);

        List<VentasPorComprobante> reporte = ventaService.contarPorComprobante();

        assertAll(
                () -> assertEquals(2, reporte.size()),
                () -> assertEquals(new VentasPorComprobante(TipoComprobante.FACTURA, 2L), reporte.get(0)),
                () -> assertEquals(new VentasPorComprobante(TipoComprobante.BOLETA, 3L), reporte.get(1))
        );
    }

    @Test
    @DisplayName("el IGV del periodo suma solo las ventas EMITIDAS")
    void igvDelPeriodo() {
        Venta v1 = venta(EstadoVenta.EMITIDA);
        v1.setIgv(new BigDecimal("54.00"));
        Venta v2 = venta(EstadoVenta.EMITIDA);
        v2.setIgv(new BigDecimal("36.00"));
        when(ventaRepository.buscarPorEstadoYPeriodo(EstadoVenta.EMITIDA, DESDE, HASTA)).thenReturn(List.of(v1, v2));

        assertEquals(new BigDecimal("90.00"), ventaService.calcularTotalIgvPeriodo(DESDE, HASTA));
    }

    @Test
    @DisplayName("con una Idempotency-Key repetida devuelve la venta original sin volver a guardar")
    void idempotenciaDevuelveLaVentaOriginal() {
        Venta original = new Venta();
        original.setId(7L);
        original.setCliente(clienteRuc);
        original.setTipoComprobante(TipoComprobante.FACTURA);
        original.setNumeroComprobante("F001-5");
        original.setFecha(FECHA);
        original.setMontoSinIgv(new BigDecimal("100.00"));
        original.setIgv(new BigDecimal("18.00"));
        original.setMontoTotal(new BigDecimal("118.00"));
        original.setTasaAplicada(new BigDecimal("0.1800"));
        original.setEstado(EstadoVenta.EMITIDA);

        when(idempotenciaService.buscarVenta(eq("clave-1"), any(), anyString())).thenReturn(Optional.of(7L));
        when(ventaRepository.findById(7L)).thenReturn(Optional.of(original));

        VentaRequest pedido = new VentaRequest("20555666777", null, null, FECHA,
                List.of(item("Mercadería", "NIU", "1", "100.00")), null, null, null);

        VentaResponse respuesta = ventaService.registrar(pedido, "clave-1");

        assertEquals(7L, respuesta.id());
        assertEquals("F001-5", respuesta.numeroComprobante());
        verify(ventaRepository, never()).save(any());
        verify(idempotenciaService, never()).reclamar(any(), any(), any());
        verify(idempotenciaService, never()).completar(any(), any(), any());
    }

    @Test
    @DisplayName("una Idempotency-Key nueva guarda la venta y su huella")
    void idempotenciaRegistraLaClave() {
        prepararFactura("F001-10");
        when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> {
            Venta venta = inv.getArgument(0);
            venta.setId(11L);
            return venta;
        });
        when(idempotenciaService.buscarVenta(eq("clave-1"), any(), anyString())).thenReturn(Optional.empty());

        VentaRequest pedido = new VentaRequest("20555666777", null, null, FECHA,
                List.of(item("Mercadería", "NIU", "1", "100.00")), null, null, null);

        VentaResponse respuesta = ventaService.registrar(pedido, "clave-1");

        assertEquals(11L, respuesta.id());
        verify(idempotenciaService).reclamar(eq("clave-1"), any(), anyString());
        verify(idempotenciaService).completar(eq("clave-1"), any(), eq(11L));
    }

    private Venta venta(EstadoVenta estado) {
        Venta venta = new Venta();
        venta.setId(7L);
        venta.setCliente(clienteDni);
        venta.setTipoComprobante(TipoComprobante.BOLETA);
        venta.setNumeroComprobante("B001-1");
        venta.setEstado(estado);
        return venta;
    }
}
