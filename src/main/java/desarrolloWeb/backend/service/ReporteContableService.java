package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.ReportesContablesDtos.BalanceComprobacion;
import desarrolloWeb.backend.dto.ReportesContablesDtos.BalanceGeneral;
import desarrolloWeb.backend.dto.ReportesContablesDtos.EstadoFinanciero;
import desarrolloWeb.backend.dto.ReportesContablesDtos.FlujoCaja;
import desarrolloWeb.backend.dto.ReportesContablesDtos.Mayor;
import desarrolloWeb.backend.dto.ReportesContablesDtos.MovimientoMayor;
import desarrolloWeb.backend.dto.ReportesContablesDtos.SaldoCuenta;
import desarrolloWeb.backend.entity.AsientoLinea;
import desarrolloWeb.backend.entity.PlanCuenta;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.repository.AsientoLineaRepository;
import desarrolloWeb.backend.repository.AsientoRepository;
import desarrolloWeb.backend.repository.PlanCuentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReporteContableService {
    private final AsientoRepository asientoRepository;
    private final AsientoLineaRepository lineaRepository;
    private final PlanCuentaRepository cuentaRepository;

    public ReporteContableService(AsientoRepository asientoRepository, AsientoLineaRepository lineaRepository,
                                  PlanCuentaRepository cuentaRepository) {
        this.asientoRepository = asientoRepository;
        this.lineaRepository = lineaRepository;
        this.cuentaRepository = cuentaRepository;
    }

    @Transactional(readOnly = true)
    public BalanceComprobacion balanceComprobacion(LocalDate hasta) {
        if (hasta == null) throw new IllegalArgumentException("Indica la fecha de corte");
        List<AsientoLinea> lineas = lineaRepository.buscarMovimientosHasta(hasta);
        Map<Long, Totales> totales = agrupar(lineas);
        List<SaldoCuenta> saldos = cuentaRepository.findAllByOrderByCodigoAsc().stream()
                .map(c -> saldo(c, totales.getOrDefault(c.getId(), new Totales())))
                .filter(s -> s.debe().signum() != 0 || s.haber().signum() != 0)
                .toList();
        BigDecimal debe = sumar(saldos, SaldoCuenta::debe);
        BigDecimal haber = sumar(saldos, SaldoCuenta::haber);
        return new BalanceComprobacion(hasta, debe, haber, saldos);
    }

    @Transactional(readOnly = true)
    public BalanceGeneral balanceGeneral(LocalDate hasta) {
        BalanceComprobacion comprobacion = balanceComprobacion(hasta);
        List<SaldoCuenta> cuentas = comprobacion.cuentas();
        BigDecimal activos = cuentas.stream().filter(c -> "ACTIVO".equals(c.tipo())).map(this::saldoNatural).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal pasivos = cuentas.stream().filter(c -> "PASIVO".equals(c.tipo())).map(this::saldoNatural).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal patrimonio = cuentas.stream().filter(c -> "PATRIMONIO".equals(c.tipo())).map(this::saldoNatural).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal resultado = estadoResultados(LocalDate.of(hasta.getYear(), 1, 1), hasta).resultadoNeto();
        return new BalanceGeneral(hasta, activos, pasivos, patrimonio, resultado,
                activos.subtract(pasivos).subtract(patrimonio).subtract(resultado), cuentas.stream()
                .filter(c -> List.of("ACTIVO", "PASIVO", "PATRIMONIO").contains(c.tipo())).toList());
    }

    @Transactional(readOnly = true)
    public EstadoFinanciero estadoResultados(LocalDate desde, LocalDate hasta) {
        validarPeriodo(desde, hasta);
        List<AsientoLinea> lineas = lineaRepository.buscarMovimientos(desde, hasta);
        Map<Long, Totales> totales = agrupar(lineas);
        List<SaldoCuenta> saldos = cuentaRepository.findAllByOrderByCodigoAsc().stream()
                .map(c -> saldo(c, totales.getOrDefault(c.getId(), new Totales())))
                .filter(s -> List.of("INGRESO", "COSTO", "GASTO").contains(s.tipo()))
                .filter(s -> s.debe().signum() != 0 || s.haber().signum() != 0)
                .toList();
        BigDecimal ingresos = saldos.stream().filter(s -> "INGRESO".equals(s.tipo())).map(this::saldoNatural).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal costos = saldos.stream().filter(s -> "COSTO".equals(s.tipo())).map(this::saldoNatural).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal gastos = saldos.stream().filter(s -> "GASTO".equals(s.tipo())).map(this::saldoNatural).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new EstadoFinanciero(desde, hasta, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                ingresos, costos, gastos, ingresos.subtract(costos).subtract(gastos), saldos);
    }

    @Transactional(readOnly = true)
    public FlujoCaja flujoCaja(LocalDate desde, LocalDate hasta) {
        validarPeriodo(desde, hasta);
        List<AsientoLinea> lineas = lineaRepository.buscarMovimientos(desde, hasta);
        Map<Long, Totales> totales = agrupar(lineas);
        List<SaldoCuenta> saldos = cuentaRepository.findAllByOrderByCodigoAsc().stream()
                .filter(c -> c.getRubroEeff() == PlanCuenta.RubroEeff.FLUJO_OPERATIVO)
                .map(c -> saldo(c, totales.getOrDefault(c.getId(), new Totales())))
                .filter(s -> s.debe().signum() != 0 || s.haber().signum() != 0)
                .toList();
        BigDecimal entradas = sumar(saldos, SaldoCuenta::debe);
        BigDecimal salidas = sumar(saldos, SaldoCuenta::haber);
        return new FlujoCaja(desde, hasta, entradas, salidas, entradas.subtract(salidas), saldos);
    }

    @Transactional(readOnly = true)
    public Mayor mayor(Long cuentaId, LocalDate desde, LocalDate hasta) {
        validarPeriodo(desde, hasta);
        PlanCuenta cuenta = cuentaRepository.findById(cuentaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la cuenta contable"));
        List<AsientoLinea> anteriores = desde.equals(LocalDate.MIN) ? List.of()
                : lineaRepository.buscarMovimientosHasta(desde.minusDays(1)).stream()
                .filter(l -> l.getCuenta().getId().equals(cuentaId)).toList();
        BigDecimal saldo = anteriores.stream().map(l -> l.getDebe().subtract(l.getHaber())).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal saldoInicial = saldo;
        List<MovimientoMayor> movimientos = new ArrayList<>();
        for (AsientoLinea linea : lineaRepository.buscarMovimientos(desde, hasta).stream()
                .filter(l -> l.getCuenta().getId().equals(cuentaId)).toList()) {
            saldo = saldo.add(linea.getDebe()).subtract(linea.getHaber());
            movimientos.add(new MovimientoMayor(linea.getAsiento().getFecha(), linea.getAsiento().getNumeroAsiento(),
                    linea.getAsiento().getDiario().getCodigo(), linea.getGlosa() == null ? linea.getAsiento().getGlosa() : linea.getGlosa(),
                    linea.getDocumentoTercero(), linea.getComprobanteRef(), linea.getDebe(), linea.getHaber(), saldo));
        }
        return new Mayor(cuenta.getCodigo(), cuenta.getNombre(), desde, hasta, saldoInicial, movimientos, saldo);
    }

    private record Totales(BigDecimal debe, BigDecimal haber) {
        Totales() { this(BigDecimal.ZERO, BigDecimal.ZERO); }
        Totales agregar(AsientoLinea l) { return new Totales(debe.add(l.getDebe()), haber.add(l.getHaber())); }
    }

    private Map<Long, Totales> agrupar(List<AsientoLinea> lineas) {
        Map<Long, Totales> resultado = new LinkedHashMap<>();
        for (AsientoLinea linea : lineas) {
            resultado.compute(linea.getCuenta().getId(), (id, t) -> (t == null ? new Totales() : t).agregar(linea));
        }
        return resultado;
    }

    private SaldoCuenta saldo(PlanCuenta cuenta, Totales t) {
        BigDecimal neto = t.debe().subtract(t.haber());
        BigDecimal saldoDeudor = neto.max(BigDecimal.ZERO);
        BigDecimal saldoAcreedor = neto.negate().max(BigDecimal.ZERO);
        return new SaldoCuenta(cuenta.getCodigo(), cuenta.getNombre(), cuenta.getTipo().name(), cuenta.getNaturaleza().name(),
                cuenta.getRubroEeff().name(), t.debe(), t.haber(), saldoDeudor, saldoAcreedor);
    }

    private BigDecimal saldoNatural(SaldoCuenta saldo) {
        return "DEUDORA".equals(saldo.naturaleza()) ? saldo.saldoDeudor().subtract(saldo.saldoAcreedor())
                : saldo.saldoAcreedor().subtract(saldo.saldoDeudor());
    }

    private static BigDecimal sumar(List<SaldoCuenta> cuentas, java.util.function.Function<SaldoCuenta, BigDecimal> campo) {
        return cuentas.stream().map(campo).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static void validarPeriodo(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null || hasta.isBefore(desde)) throw new IllegalArgumentException("Indica un periodo válido");
    }
}
