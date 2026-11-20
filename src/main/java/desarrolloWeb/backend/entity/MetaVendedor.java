package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/* Meta mensual de ventas (sin IGV) de un vendedor y su comisión.
   umbral: avance mínimo para cobrar comisión (1.0000 = 100 % de la meta; 0 = siempre) */
@Entity
@Table(name = "metas_vendedor")
public class MetaVendedor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String usuario;

    @Column(nullable = false)
    private Integer anio;

    @Column(nullable = false)
    private Integer mes;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal meta;

    @Column(name = "porcentaje_comision", nullable = false, precision = 5, scale = 4)
    private BigDecimal porcentajeComision;

    @Column(nullable = false, precision = 5, scale = 4)
    private BigDecimal umbral = BigDecimal.ZERO;

    /* Pago programado de la comisión (evita pagarla dos veces) */
    @Column(name = "pago_id")
    private Long pagoId;

    public Long getId() { return id; }
    public String getUsuario() { return usuario; }
    public void setUsuario(String usuario) { this.usuario = usuario; }
    public Integer getAnio() { return anio; }
    public void setAnio(Integer anio) { this.anio = anio; }
    public Integer getMes() { return mes; }
    public void setMes(Integer mes) { this.mes = mes; }
    public BigDecimal getMeta() { return meta; }
    public void setMeta(BigDecimal meta) { this.meta = meta; }
    public BigDecimal getPorcentajeComision() { return porcentajeComision; }
    public void setPorcentajeComision(BigDecimal porcentajeComision) { this.porcentajeComision = porcentajeComision; }
    public BigDecimal getUmbral() { return umbral; }
    public void setUmbral(BigDecimal umbral) { this.umbral = umbral; }
    public Long getPagoId() { return pagoId; }
    public void setPagoId(Long pagoId) { this.pagoId = pagoId; }
}
