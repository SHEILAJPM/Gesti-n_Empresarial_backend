package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "depreciacion_mensual",
        uniqueConstraints = @UniqueConstraint(name = "uk_dep_mensual_activo_periodo", columnNames = {"activo_id", "anio", "mes"}))
public class DepreciacionMensual {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "activo_id", nullable = false)
    private ActivoFijo activo;

    @Column(nullable = false)
    private int anio;

    @Column(nullable = false)
    private int mes;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal monto;

    @Column(name = "depreciacion_acumulada_desp", nullable = false, precision = 14, scale = 2)
    private BigDecimal depreciacionAcumuladaDespues;

    @Column(name = "valor_neto_despues", nullable = false, precision = 14, scale = 2)
    private BigDecimal valorNetoDespues;

    @Column(name = "asiento_id")
    private Long asientoId;

    @Column(name = "calculada_por", nullable = false, length = 50)
    private String calculadaPor;

    @Column(name = "calculada_en", nullable = false)
    private LocalDateTime calculadaEn;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ActivoFijo getActivo() { return activo; }
    public void setActivo(ActivoFijo activo) { this.activo = activo; }
    public int getAnio() { return anio; }
    public void setAnio(int anio) { this.anio = anio; }
    public int getMes() { return mes; }
    public void setMes(int mes) { this.mes = mes; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    public BigDecimal getDepreciacionAcumuladaDespues() { return depreciacionAcumuladaDespues; }
    public void setDepreciacionAcumuladaDespues(BigDecimal depreciacionAcumuladaDespues) { this.depreciacionAcumuladaDespues = depreciacionAcumuladaDespues; }
    public BigDecimal getValorNetoDespues() { return valorNetoDespues; }
    public void setValorNetoDespues(BigDecimal valorNetoDespues) { this.valorNetoDespues = valorNetoDespues; }
    public Long getAsientoId() { return asientoId; }
    public void setAsientoId(Long asientoId) { this.asientoId = asientoId; }
    public String getCalculadaPor() { return calculadaPor; }
    public void setCalculadaPor(String calculadaPor) { this.calculadaPor = calculadaPor; }
    public LocalDateTime getCalculadaEn() { return calculadaEn; }
    public void setCalculadaEn(LocalDateTime calculadaEn) { this.calculadaEn = calculadaEn; }
}
