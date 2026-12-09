package desarrolloWeb.backend.service;

import desarrolloWeb.backend.entity.AsientoLinea;
import desarrolloWeb.backend.entity.PlanCuenta;
import desarrolloWeb.backend.repository.AsientoLineaRepository;
import desarrolloWeb.backend.repository.AsientoRepository;
import desarrolloWeb.backend.repository.PlanCuentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReporteContableServiceTest {
    private final AsientoRepository asientoRepository = mock(AsientoRepository.class);
    private final AsientoLineaRepository lineaRepository = mock(AsientoLineaRepository.class);
    private final PlanCuentaRepository cuentaRepository = mock(PlanCuentaRepository.class);
    private final ReporteContableService servicio = new ReporteContableService(asientoRepository, lineaRepository, cuentaRepository);
    private PlanCuenta ingreso;
    private PlanCuenta gasto;

    @BeforeEach
    void setUp() {
        ingreso = cuenta(1L, "7011", PlanCuenta.TipoCuenta.INGRESO, PlanCuenta.Naturaleza.ACREEDORA);
        gasto = cuenta(2L, "6311", PlanCuenta.TipoCuenta.GASTO, PlanCuenta.Naturaleza.DEUDORA);
        when(cuentaRepository.findAllByOrderByCodigoAsc()).thenReturn(List.of(ingreso, gasto));
    }

    @Test
    void balanceComprobacionCuadraLosMovimientos() {
        when(lineaRepository.buscarMovimientosHasta(LocalDate.of(2026, 3, 31))).thenReturn(List.of(
                linea(ingreso, "0.00", "100.00"), linea(gasto, "30.00", "0.00")));
        var balance = servicio.balanceComprobacion(LocalDate.of(2026, 3, 31));
        assertEquals(new BigDecimal("30.00"), balance.totalDebe());
        assertEquals(new BigDecimal("100.00"), balance.totalHaber());
        assertEquals(new BigDecimal("100.00"), balance.cuentas().getFirst().saldoAcreedor());
    }

    @Test
    void estadoResultadosCalculaResultadoNetoConNaturalezaDeCuenta() {
        LocalDate desde = LocalDate.of(2026, 3, 1);
        LocalDate hasta = LocalDate.of(2026, 3, 31);
        when(lineaRepository.buscarMovimientos(desde, hasta)).thenReturn(List.of(
                linea(ingreso, "0.00", "100.00"), linea(gasto, "30.00", "0.00")));
        var resultado = servicio.estadoResultados(desde, hasta);
        assertEquals(new BigDecimal("100.00"), resultado.ingresos());
        assertEquals(new BigDecimal("30.00"), resultado.gastos());
        assertEquals(new BigDecimal("70.00"), resultado.resultadoNeto());
    }

    private static PlanCuenta cuenta(Long id, String codigo, PlanCuenta.TipoCuenta tipo, PlanCuenta.Naturaleza naturaleza) {
        PlanCuenta cuenta = new PlanCuenta();
        cuenta.setId(id);
        cuenta.setCodigo(codigo);
        cuenta.setNombre(codigo);
        cuenta.setTipo(tipo);
        cuenta.setNaturaleza(naturaleza);
        cuenta.setRubroEeff(PlanCuenta.RubroEeff.NA);
        return cuenta;
    }

    private static AsientoLinea linea(PlanCuenta cuenta, String debe, String haber) {
        AsientoLinea linea = new AsientoLinea();
        linea.setCuenta(cuenta);
        linea.setDebe(new BigDecimal(debe));
        linea.setHaber(new BigDecimal(haber));
        return linea;
    }
}
