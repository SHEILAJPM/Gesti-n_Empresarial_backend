package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;

/* Descuento que se repite cada mes en la planilla hasta que termina:
   - ADELANTO: adelanto de sueldo autorizado; se descuenta la cuota hasta cubrir el saldo
   - RETENCION_JUDICIAL: monto fijo ordenado por un juez
   - RETENCION_ALIMENTOS: porcentaje del neto ordenado por un juez de familia (hasta 60 %) */
@Entity
@Table(name = "descuentos_programados")
public class DescuentoProgramado {

    public enum Tipo {
        ADELANTO("Adelanto de sueldo"),
        RETENCION_JUDICIAL("Retención judicial"),
        RETENCION_ALIMENTOS("Retención por alimentos");

        private final String texto;

        Tipo(String texto) { this.texto = texto; }

        public String texto() { return texto; }

        public boolean judicial() { return this != ADELANTO; }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trabajador_id", nullable = false)
    private Long trabajadorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private Tipo tipo;

    @Column(precision = 12, scale = 2)
    private BigDecimal cuota;

    @Column(precision = 5, scale = 2)
    private BigDecimal porcentaje;

    // Lo que falta descontar de un adelanto
    @Column(precision = 12, scale = 2)
    private BigDecimal saldo;

    // Primer y último mes en que se aplica (se guarda el día 1 del mes)
    @Column(nullable = false)
    private LocalDate desde;

    private LocalDate hasta;

    // Expediente judicial o documento que autoriza el adelanto
    @Column(nullable = false, length = 150)
    private String referencia;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "registrado_por", nullable = false, length = 50)
    private String registradoPor;

    @Column(name = "registrado_en", nullable = false)
    private LocalDateTime registradoEn;

    @Column(name = "finalizado_por", length = 50)
    private String finalizadoPor;

    @Column(name = "finalizado_en")
    private LocalDateTime finalizadoEn;

    /* Se aplica en la planilla de ese mes */
    public boolean vigenteEn(YearMonth periodo) {
        if (!activo || YearMonth.from(desde).isAfter(periodo)) return false;
        if (hasta != null && YearMonth.from(hasta).isBefore(periodo)) return false;
        return tipo != Tipo.ADELANTO || (saldo != null && saldo.signum() > 0);
    }

    public Long getId() { return id; }
    public Long getTrabajadorId() { return trabajadorId; }
    public void setTrabajadorId(Long trabajadorId) { this.trabajadorId = trabajadorId; }
    public Tipo getTipo() { return tipo; }
    public void setTipo(Tipo tipo) { this.tipo = tipo; }
    public BigDecimal getCuota() { return cuota; }
    public void setCuota(BigDecimal cuota) { this.cuota = cuota; }
    public BigDecimal getPorcentaje() { return porcentaje; }
    public void setPorcentaje(BigDecimal porcentaje) { this.porcentaje = porcentaje; }
    public BigDecimal getSaldo() { return saldo; }
    public void setSaldo(BigDecimal saldo) { this.saldo = saldo; }
    public LocalDate getDesde() { return desde; }
    public void setDesde(LocalDate desde) { this.desde = desde; }
    public LocalDate getHasta() { return hasta; }
    public void setHasta(LocalDate hasta) { this.hasta = hasta; }
    public String getReferencia() { return referencia; }
    public void setReferencia(String referencia) { this.referencia = referencia; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public String getRegistradoPor() { return registradoPor; }
    public void setRegistradoPor(String registradoPor) { this.registradoPor = registradoPor; }
    public LocalDateTime getRegistradoEn() { return registradoEn; }
    public void setRegistradoEn(LocalDateTime registradoEn) { this.registradoEn = registradoEn; }
    public String getFinalizadoPor() { return finalizadoPor; }
    public void setFinalizadoPor(String finalizadoPor) { this.finalizadoPor = finalizadoPor; }
    public LocalDateTime getFinalizadoEn() { return finalizadoEn; }
    public void setFinalizadoEn(LocalDateTime finalizadoEn) { this.finalizadoEn = finalizadoEn; }
}
