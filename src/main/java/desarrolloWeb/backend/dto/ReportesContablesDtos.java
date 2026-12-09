package desarrolloWeb.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class ReportesContablesDtos {
    private ReportesContablesDtos() {}

    public record SaldoCuenta(String codigo, String nombre, String tipo, String naturaleza,
                              String rubroEeff, BigDecimal debe, BigDecimal haber,
                              BigDecimal saldoDeudor, BigDecimal saldoAcreedor) {}

    public record BalanceComprobacion(LocalDate hasta, BigDecimal totalDebe, BigDecimal totalHaber,
                                      List<SaldoCuenta> cuentas) {}

    public record BalanceGeneral(LocalDate hasta, BigDecimal activos, BigDecimal pasivos,
                                 BigDecimal patrimonio, BigDecimal resultadoDelEjercicio,
                                 BigDecimal diferencia, List<SaldoCuenta> cuentas) {}

    public record EstadoFinanciero(LocalDate desde, LocalDate hasta, BigDecimal activos,
                                   BigDecimal pasivos, BigDecimal patrimonio, BigDecimal ingresos,
                                   BigDecimal costos, BigDecimal gastos, BigDecimal resultadoNeto,
                                   List<SaldoCuenta> cuentas) {}

    public record FlujoCaja(LocalDate desde, LocalDate hasta, BigDecimal entradas,
                            BigDecimal salidas, BigDecimal flujoNeto, List<SaldoCuenta> cuentas) {}

    public record MovimientoMayor(LocalDate fecha, String numeroAsiento, String diario, String glosa,
                                  String tercero, String comprobante, BigDecimal debe, BigDecimal haber,
                                  BigDecimal saldo) {}

    public record Mayor(String cuentaCodigo, String cuentaNombre, LocalDate desde, LocalDate hasta,
                        BigDecimal saldoInicial, List<MovimientoMayor> movimientos, BigDecimal saldoFinal) {}
}
