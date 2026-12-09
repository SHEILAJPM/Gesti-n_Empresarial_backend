package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.AsientoDtos.CrearRequest;
import desarrolloWeb.backend.dto.AsientoDtos.LineaRequest;
import desarrolloWeb.backend.entity.Asiento;
import desarrolloWeb.backend.entity.AsientoLinea;
import desarrolloWeb.backend.entity.Diario;
import desarrolloWeb.backend.entity.PeriodoContable;
import desarrolloWeb.backend.entity.PlanCuenta;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.AsientoRepository;
import desarrolloWeb.backend.repository.CentroCostoRepository;
import desarrolloWeb.backend.repository.DiarioRepository;
import desarrolloWeb.backend.repository.PeriodoContableRepository;
import desarrolloWeb.backend.repository.PlanCuentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("AsientoService")
class AsientoServiceTest {
    private final AsientoRepository asientoRepository = mock(AsientoRepository.class);
    private final PeriodoContableRepository periodoRepository = mock(PeriodoContableRepository.class);
    private final DiarioRepository diarioRepository = mock(DiarioRepository.class);
    private final PlanCuentaRepository cuentaRepository = mock(PlanCuentaRepository.class);
    private final CentroCostoRepository centroCostoRepository = mock(CentroCostoRepository.class);
    private final Clock reloj = Clock.fixed(Instant.parse("2026-03-12T12:00:00Z"), ZoneId.of("America/Lima"));
    private AsientoService servicio;
    private PeriodoContable periodo;
    private Diario diario;
    private PlanCuenta cuentaDebe;
    private PlanCuenta cuentaHaber;

    @BeforeEach
    void setUp() {
        servicio = new AsientoService(asientoRepository, periodoRepository, diarioRepository, cuentaRepository,
                centroCostoRepository, reloj);
        periodo = new PeriodoContable();
        periodo.setId(7L);
        periodo.setAnio(2026);
        periodo.setMes(3);
        diario = new Diario();
        diario.setId(2L);
        diario.setCodigo("01");
        diario.setActivo(true);
        cuentaDebe = cuenta(10L, "1212");
        cuentaHaber = cuenta(11L, "7011");
        when(periodoRepository.buscarParaActualizar(2026, 3)).thenReturn(Optional.of(periodo));
        when(diarioRepository.findById(2L)).thenReturn(Optional.of(diario));
        when(cuentaRepository.findById(10L)).thenReturn(Optional.of(cuentaDebe));
        when(cuentaRepository.findById(11L)).thenReturn(Optional.of(cuentaHaber));
        when(asientoRepository.saveAndFlush(any(Asiento.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(periodoRepository.save(any(PeriodoContable.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("contabiliza cuando debe y haber cuadran")
    void contabilizaPartidaDoble() {
        var response = servicio.contabilizar(request("100.00", "100.00"), "conta");
        assertEquals(new BigDecimal("100.00"), response.totalDebe());
        assertEquals(response.totalDebe(), response.totalHaber());
        assertEquals(2, response.lineas().size());
        assertTrue(response.numeroAsiento().length() <= 30);
    }

    @Test
    @DisplayName("rechaza asientos descuadrados antes de persistir")
    void rechazaDescuadre() {
        assertThrows(ReglaNegocioException.class,
                () -> servicio.contabilizar(request("100.00", "99.99"), "conta"));
        verify(asientoRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("revierte con líneas invertidas y deja el asiento original marcado como revertido")
    void reversaAsiento() {
        Asiento original = asiento(20L);
        AsientoLinea lineaDebe = linea(cuentaDebe, "100.00", "0.00");
        AsientoLinea lineaHaber = linea(cuentaHaber, "0.00", "100.00");
        original.agregarLinea(lineaDebe);
        original.agregarLinea(lineaHaber);
        when(asientoRepository.buscarParaActualizar(20L)).thenReturn(Optional.of(original));
        when(asientoRepository.existsByReversoDeId(20L)).thenReturn(false);

        var reverse = servicio.reversar(20L, LocalDate.of(2026, 3, 20), "Reverso de prueba", "conta");

        assertEquals(Asiento.Estado.REVERTIDO, original.getEstado());
        assertEquals(20L, reverse.reversoDeId());
        assertEquals(new BigDecimal("100.00"), reverse.lineas().get(0).haber());
        assertEquals(new BigDecimal("100.00"), reverse.lineas().get(1).debe());
        verify(asientoRepository).saveAndFlush(any(Asiento.class));
    }

    @Test
    @DisplayName("impide cerrar dos veces el mismo periodo")
    void impideCerrarPeriodoCerrado() {
        periodo.setEstado(PeriodoContable.Estado.CERRADO);
        assertThrows(ReglaNegocioException.class,
                () -> servicio.cerrarPeriodo(2026, 3, "cierre", "conta"));
        verify(periodoRepository, never()).save(any());
    }

    @Test
    @DisplayName("cierra el periodo y registra usuario y fecha")
    void cierraPeriodo() {
        var cerrado = servicio.cerrarPeriodo(2026, 3, "Cierre mensual", "conta");
        assertEquals(PeriodoContable.Estado.CERRADO, cerrado.getEstado());
        assertEquals("conta", cerrado.getCerradoPor());
        assertNotNull(cerrado.getCerradoEn());
    }

    private static CrearRequest request(String debe, String haber) {
        return new CrearRequest(LocalDate.of(2026, 3, 10), 2L, "Venta", "VENTA", 44L, "PEN",
                BigDecimal.ONE.setScale(4), List.of(
                new LineaRequest(10L, null, "Cuenta por cobrar", new BigDecimal(debe), BigDecimal.ZERO, null, "F001-44"),
                new LineaRequest(11L, null, "Ingreso", BigDecimal.ZERO, new BigDecimal(haber), null, "F001-44")));
    }

    private static PlanCuenta cuenta(Long id, String codigo) {
        PlanCuenta c = new PlanCuenta();
        c.setId(id);
        c.setCodigo(codigo);
        c.setNombre(codigo);
        c.setActivo(true);
        c.setAceptaMovimiento(true);
        return c;
    }

    private Asiento asiento(Long id) {
        Asiento a = new Asiento();
        a.setId(id);
        a.setNumeroAsiento("AC-2026-00000000000000000001");
        a.setFecha(LocalDate.of(2026, 3, 10));
        a.setPeriodo(periodo);
        a.setDiario(diario);
        a.setGlosa("Venta");
        a.setOrigenTipo("VENTA");
        a.setOrigenId(44L);
        a.setMoneda("PEN");
        a.setTipoCambio(BigDecimal.ONE);
        a.setTotalDebe(new BigDecimal("100.00"));
        a.setTotalHaber(new BigDecimal("100.00"));
        a.setCreadoPor("conta");
        a.setCreadoEn(LocalDate.of(2026, 3, 10).atStartOfDay());
        return a;
    }

    private static AsientoLinea linea(PlanCuenta cuenta, String debe, String haber) {
        AsientoLinea l = new AsientoLinea();
        l.setCuenta(cuenta);
        l.setDebe(new BigDecimal(debe));
        l.setHaber(new BigDecimal(haber));
        return l;
    }
}
