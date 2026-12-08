package desarrolloWeb.backend.service;

import desarrolloWeb.backend.config.FacturacionProperties;
import desarrolloWeb.backend.dto.RespuestaFacturacion;
import desarrolloWeb.backend.dto.VentaResponse;
import desarrolloWeb.backend.entity.Cliente;
import desarrolloWeb.backend.entity.EstadoBaja;
import desarrolloWeb.backend.entity.EstadoSunat;
import desarrolloWeb.backend.entity.EstadoVenta;
import desarrolloWeb.backend.entity.FormaPago;
import desarrolloWeb.backend.entity.TipoComprobante;
import desarrolloWeb.backend.entity.TipoDocumento;
import desarrolloWeb.backend.entity.Venta;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.ClienteRepository;
import desarrolloWeb.backend.repository.ProductoRepository;
import desarrolloWeb.backend.repository.VentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/* Anulación con baja pendiente: si el proveedor falla, la venta queda anulada y la baja en ERROR.
   El reintento vuelve a llamar solo cuando hay algo pendiente y conserva el número de intentos. */
@ExtendWith(MockitoExtension.class)
@DisplayName("Anulación y baja de comprobantes")
class AnulacionBajaTest {

    @Test
    @DisplayName("el backoff de bajas crece hasta un tope de treinta minutos")
    void backoffBaja() {
        assertEquals(java.time.Duration.ofMinutes(1), FacturacionService.esperaReintento(1));
        assertEquals(java.time.Duration.ofMinutes(8), FacturacionService.esperaReintento(4));
        assertEquals(java.time.Duration.ofMinutes(30), FacturacionService.esperaReintento(6));
        assertEquals(java.time.Duration.ofMinutes(30), FacturacionService.esperaReintento(20));
    }

    private static final FacturacionProperties PROPIEDADES = new FacturacionProperties("simulador",
            new FacturacionProperties.Apisunat("https://back.apisunat.com", "persona-1", "token-dev"),
            new FacturacionProperties.Emisor("20000000001", "PRINCIPE S.A.C.", "", "", "150101"));

    @Mock private VentaRepository ventaRepository;
    @Mock private ClienteRepository clienteRepository;
    @Mock private ConfiguracionTributariaService configuracionService;
    @Mock private ProductoRepository productoRepository;
    @Mock private InventarioService inventarioService;
    @Mock private CorrelativoService correlativoService;
    @Mock private IdempotenciaService idempotenciaService;
    @Mock private FacturacionElectronica proveedor;

    private VentaService ventaService;

    @BeforeEach
    void preparar() {
        FacturacionService facturacionService = new FacturacionService(proveedor, PROPIEDADES);
        ventaService = new VentaService(ventaRepository, clienteRepository, configuracionService,
                facturacionService, productoRepository, inventarioService, correlativoService,
                idempotenciaService);
        lenient().when(proveedor.nombre()).thenReturn("SIMULADOR");
    }

    @Test
    @DisplayName("anular un comprobante aceptado envía la baja y la deja ACEPTADA")
    void anularAceptadoEnviaBaja() {
        Venta venta = venta(EstadoVenta.EMITIDA, EstadoSunat.ACEPTADO);
        when(ventaRepository.findById(7L)).thenReturn(Optional.of(venta));
        when(proveedor.anular(anyString(), anyString()))
                .thenReturn(RespuestaFacturacion.de(EstadoSunat.ACEPTADO, "DOC-1", "Baja aceptada"));

        VentaResponse respuesta = ventaService.anular(7L);

        assertAll(
                () -> assertEquals(EstadoVenta.ANULADA, respuesta.estado()),
                () -> assertEquals(EstadoBaja.ACEPTADA, respuesta.baja().estado()),
                () -> assertEquals(1, respuesta.baja().intentos()),
                () -> assertNotNull(respuesta.baja().fechaAceptacion())
        );
    }

    @Test
    @DisplayName("si el proveedor está caído la venta se anula y la baja queda en ERROR con su mensaje")
    void proveedorCaidoDejaBajaEnError() {
        Venta venta = venta(EstadoVenta.EMITIDA, EstadoSunat.ACEPTADO);
        when(ventaRepository.findById(7L)).thenReturn(Optional.of(venta));
        when(proveedor.anular(anyString(), anyString())).thenThrow(new IllegalStateException("sin conexión"));

        VentaResponse respuesta = ventaService.anular(7L);

        assertAll(
                () -> assertEquals(EstadoVenta.ANULADA, respuesta.estado()),
                () -> assertEquals(EstadoBaja.ERROR, respuesta.baja().estado()),
                () -> assertEquals(1, respuesta.baja().intentos()),
                () -> assertTrue(respuesta.baja().mensaje().contains("sin conexión")),
                () -> assertEquals(null, respuesta.baja().fechaAceptacion())
        );
    }

    @Test
    @DisplayName("una respuesta PENDIENTE del proveedor deja la baja como PENDIENTE")
    void proveedorPendienteDejaBajaPendiente() {
        Venta venta = venta(EstadoVenta.EMITIDA, EstadoSunat.ACEPTADO);
        when(ventaRepository.findById(7L)).thenReturn(Optional.of(venta));
        when(proveedor.anular(anyString(), anyString()))
                .thenReturn(RespuestaFacturacion.de(EstadoSunat.PENDIENTE, "DOC-1", "En proceso"));

        assertEquals(EstadoBaja.PENDIENTE, ventaService.anular(7L).baja().estado());
    }

    @Test
    @DisplayName("reintentar tras un fallo acepta la baja y suma el segundo intento")
    void reintentarTrasFalloLaAcepta() {
        Venta venta = venta(EstadoVenta.ANULADA, EstadoSunat.ACEPTADO);
        venta.getBaja().setEstado(EstadoBaja.ERROR);
        venta.getBaja().setIntentos(1);
        when(ventaRepository.findById(7L)).thenReturn(Optional.of(venta));
        when(proveedor.anular(anyString(), anyString()))
                .thenReturn(RespuestaFacturacion.de(EstadoSunat.ACEPTADO, "DOC-1", "Baja aceptada"));

        VentaResponse respuesta = ventaService.reintentarBaja(7L);

        assertAll(
                () -> assertEquals(EstadoBaja.ACEPTADA, respuesta.baja().estado()),
                () -> assertEquals(2, respuesta.baja().intentos()),
                () -> assertNotNull(respuesta.baja().fechaAceptacion())
        );
    }

    @Test
    @DisplayName("reintentar una baja ya aceptada es idempotente y no llama al proveedor")
    void reintentarAceptadaNoLlamaAlProveedor() {
        Venta venta = venta(EstadoVenta.ANULADA, EstadoSunat.ACEPTADO);
        venta.getBaja().setEstado(EstadoBaja.ACEPTADA);
        venta.getBaja().setIntentos(1);
        when(ventaRepository.findById(7L)).thenReturn(Optional.of(venta));

        VentaResponse respuesta = ventaService.reintentarBaja(7L);

        verify(proveedor, never()).anular(anyString(), anyString());
        assertEquals(EstadoBaja.ACEPTADA, respuesta.baja().estado());
        assertEquals(1, respuesta.baja().intentos());
    }

    @Test
    @DisplayName("un comprobante no aceptado por SUNAT no requiere baja y no llama al proveedor")
    void comprobanteNoAceptadoNoRequiereBaja() {
        Venta venta = venta(EstadoVenta.EMITIDA, EstadoSunat.NO_ENVIADO);
        when(ventaRepository.findById(7L)).thenReturn(Optional.of(venta));

        VentaResponse respuesta = ventaService.anular(7L);

        verify(proveedor, never()).anular(anyString(), anyString());
        assertEquals(EstadoBaja.NO_REQUERIDA, respuesta.baja().estado());
    }

    @Test
    @DisplayName("reintentar la baja de una venta que no está anulada lanza 409")
    void reintentarVentaNoAnuladaFalla() {
        Venta venta = venta(EstadoVenta.EMITIDA, EstadoSunat.ACEPTADO);
        when(ventaRepository.findById(7L)).thenReturn(Optional.of(venta));

        assertThrows(ReglaNegocioException.class, () -> ventaService.reintentarBaja(7L));
        verify(proveedor, never()).anular(anyString(), anyString());
    }

    @Test
    @DisplayName("reintentar una baja cuando SUNAT nunca aceptó el comprobante lanza 409")
    void reintentarSinComprobanteAceptadoFalla() {
        Venta venta = venta(EstadoVenta.ANULADA, EstadoSunat.NO_ENVIADO);
        venta.getBaja().setEstado(EstadoBaja.ERROR);
        when(ventaRepository.findById(7L)).thenReturn(Optional.of(venta));

        assertThrows(ReglaNegocioException.class, () -> ventaService.reintentarBaja(7L));
        verify(proveedor, never()).anular(anyString(), anyString());
    }

    @Test
    @DisplayName("el reintento programado ignora las ventas que no están anuladas")
    void reintentoProgramadoIgnoraVentaEmitida() {
        Venta venta = venta(EstadoVenta.EMITIDA, EstadoSunat.ACEPTADO);
        when(ventaRepository.findById(7L)).thenReturn(Optional.of(venta));

        ventaService.reintentarBajaProgramada(7L);

        verify(proveedor, never()).anular(anyString(), anyString());
    }

    private Venta venta(EstadoVenta estado, EstadoSunat sunat) {
        Cliente cliente = new Cliente();
        cliente.setId(1L);
        cliente.setDocumento("10203040");
        cliente.setNombre("Carlos Mendoza");
        cliente.setTipoDocumento(TipoDocumento.DNI);

        Venta venta = new Venta();
        venta.setId(7L);
        venta.setCliente(cliente);
        venta.setTipoComprobante(TipoComprobante.BOLETA);
        venta.setNumeroComprobante("B001-1");
        venta.setFecha(LocalDate.now(PortalService.ZONA));
        venta.setMontoSinIgv(new BigDecimal("100.00"));
        venta.setIgv(new BigDecimal("18.00"));
        venta.setMontoTotal(new BigDecimal("118.00"));
        venta.setTasaAplicada(new BigDecimal("0.1800"));
        venta.setFormaPago(FormaPago.CONTADO);
        venta.setEstado(estado);
        venta.getSunat().setEstado(sunat);
        if (sunat == EstadoSunat.ACEPTADO) {
            venta.getSunat().setDocumentId("DOC-1");
        }
        return venta;
    }
}
