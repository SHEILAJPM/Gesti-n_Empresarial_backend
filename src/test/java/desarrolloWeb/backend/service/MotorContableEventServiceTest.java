package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.AsientoDtos.CrearRequest;
import desarrolloWeb.backend.dto.AsientoDtos.Response;
import desarrolloWeb.backend.entity.Asiento;
import desarrolloWeb.backend.entity.Diario;
import desarrolloWeb.backend.entity.EventoContablePendiente;
import desarrolloWeb.backend.entity.PlanCuenta;
import desarrolloWeb.backend.entity.ReglaContable;
import desarrolloWeb.backend.entity.ReglaContableLinea;
import desarrolloWeb.backend.entity.TipoComprobante;
import desarrolloWeb.backend.evento.EventosContables.VentaContabilizableEvent;
import desarrolloWeb.backend.repository.AsientoRepository;
import desarrolloWeb.backend.repository.EventoContablePendienteRepository;
import desarrolloWeb.backend.repository.MovimientoBancarioRepository;
import desarrolloWeb.backend.repository.ReglaContableRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MotorContableEventServiceTest {
    private final EventoContablePendienteRepository eventoRepository = mock(EventoContablePendienteRepository.class);
    private final ReglaContableRepository reglaRepository = mock(ReglaContableRepository.class);
    private final AsientoService asientoService = mock(AsientoService.class);
    private final AsientoRepository asientoRepository = mock(AsientoRepository.class);
    private final MovimientoBancarioRepository movimientoRepository = mock(MovimientoBancarioRepository.class);
    private final MotorContableEventService service = new MotorContableEventService(eventoRepository, reglaRepository,
            asientoService, asientoRepository, movimientoRepository);

    @BeforeEach
    void setup() {
        when(eventoRepository.save(any(EventoContablePendiente.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void persistEventoOperativoConPayload() {
        service.recibir(eventoVenta());
        ArgumentCaptor<EventoContablePendiente> captor = ArgumentCaptor.forClass(EventoContablePendiente.class);
        verify(eventoRepository).save(captor.capture());
        assertEquals("VENTA", captor.getValue().getEventoTipo());
        assertEquals("VENTA", captor.getValue().getOrigenTipo());
        assertTrue(captor.getValue().getPayloadJson().contains("\"fecha\":[2026,3,15]"));
        assertEquals(EventoContablePendiente.Estado.PENDIENTE, captor.getValue().getEstado());
    }

    @Test
    void contabilizaConReglaActivaYMarcaEventoProcesado() {
        EventoContablePendiente pending = pending();
        when(eventoRepository.findTop50ByEstadoInOrderByCreadoEnAsc(any())).thenReturn(List.of(pending));
        when(reglaRepository.buscarActivasPorEvento("VENTA")).thenReturn(List.of(reglaVenta()));
        when(asientoService.contabilizar(any(CrearRequest.class), eq("conta"))).thenReturn(response());

        service.procesarPendientes();

        ArgumentCaptor<CrearRequest> request = ArgumentCaptor.forClass(CrearRequest.class);
        verify(asientoService).contabilizar(request.capture(), eq("conta"));
        assertEquals(new BigDecimal("118.00"), request.getValue().lineas().getFirst().debe());
        assertEquals(new BigDecimal("100.00"), request.getValue().lineas().get(1).haber());
        assertEquals(new BigDecimal("18.00"), request.getValue().lineas().getLast().haber());
        assertEquals(EventoContablePendiente.Estado.PROCESADO, pending.getEstado());
        assertEquals(1, pending.getIntentos());
        assertNotNull(pending.getProcesadoEn());
    }

    @Test
    void conservaEventoEnErrorCuandoFaltaLaReglaDeNegocio() {
        EventoContablePendiente pending = pending();
        when(eventoRepository.findTop50ByEstadoInOrderByCreadoEnAsc(any())).thenReturn(List.of(pending));
        when(reglaRepository.buscarActivasPorEvento("VENTA")).thenReturn(List.of());

        service.procesarPendientes();

        assertEquals(EventoContablePendiente.Estado.ERROR, pending.getEstado());
        assertTrue(pending.getUltimoError().contains("No hay regla"));
        assertEquals(1, pending.getIntentos());
        verifyNoInteractions(asientoService);
    }

    private static VentaContabilizableEvent eventoVenta() {
        return new VentaContabilizableEvent(10L, "F001-1", LocalDate.of(2026, 3, 15), TipoComprobante.FACTURA,
                new BigDecimal("100.00"), new BigDecimal("18.00"), new BigDecimal("118.00"), "20123456789", "conta", false);
    }

    private EventoContablePendiente pending() {
        EventoContablePendiente p = new EventoContablePendiente();
        p.setId(3L);
        p.setEventoTipo("VENTA");
        p.setOrigenTipo("VENTA");
        p.setOrigenId(10L);
        p.setPayloadJson("{\"ventaId\":10,\"numeroComprobante\":\"F001-1\",\"fecha\":\"2026-03-15\","
                + "\"tipoComprobante\":\"FACTURA\",\"base\":100.00,\"igv\":18.00,\"total\":118.00,"
                + "\"documentoCliente\":\"20123456789\",\"usuario\":\"conta\",\"esAnulacion\":false}");
        p.setEstado(EventoContablePendiente.Estado.PENDIENTE);
        p.setCreadoEn(LocalDateTime.of(2026, 3, 15, 10, 0));
        return p;
    }

    private static ReglaContable reglaVenta() {
        Diario diario = new Diario();
        diario.setId(2L);
        diario.setCodigo("01");
        ReglaContable r = new ReglaContable();
        r.setEventoTipo("VENTA");
        r.setDiario(diario);
        r.setDescripcion("Venta general");
        r.agregarLinea(reglaLinea(1, ReglaContableLinea.Lado.DEBE, cuenta(1L), ReglaContableLinea.FormulaMonto.TOTAL));
        r.agregarLinea(reglaLinea(2, ReglaContableLinea.Lado.HABER, cuenta(2L), ReglaContableLinea.FormulaMonto.BASE));
        r.agregarLinea(reglaLinea(3, ReglaContableLinea.Lado.HABER, cuenta(3L), ReglaContableLinea.FormulaMonto.IGV));
        return r;
    }

    private static ReglaContableLinea reglaLinea(int orden, ReglaContableLinea.Lado lado,
                                                  PlanCuenta cuenta, ReglaContableLinea.FormulaMonto formula) {
        ReglaContableLinea l = new ReglaContableLinea();
        l.setOrden(orden);
        l.setLado(lado);
        l.setCuenta(cuenta);
        l.setFormulaMonto(formula);
        l.setGlosaPlantilla("{referencia}");
        return l;
    }

    private static PlanCuenta cuenta(Long id) {
        PlanCuenta c = new PlanCuenta();
        c.setId(id);
        c.setCodigo("12" + id);
        c.setNombre("Cuenta");
        return c;
    }

    private static Response response() {
        return new Response(5L, "AC-2026-00000000000000000001", LocalDate.of(2026, 3, 15), 2026, 3,
                "01", "Venta F001-1", "VENTA", 10L, Asiento.Estado.CONTABILIZADO, null, "PEN",
                new BigDecimal("1.0000"), new BigDecimal("118.00"), new BigDecimal("118.00"),
                "conta", LocalDateTime.of(2026, 3, 15, 10, 1), List.of());
    }
}
