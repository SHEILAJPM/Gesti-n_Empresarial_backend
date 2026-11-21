package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "alistamiento_lineas")
public class AlistamientoLinea {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "venta_id", nullable = false)
    private Long ventaId;

    /* N.° de línea de la venta */
    @Column(nullable = false)
    private Integer orden;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal alistado = BigDecimal.ZERO;

    public AlistamientoLinea() {
    }

    public AlistamientoLinea(Long ventaId, Integer orden) {
        this.ventaId = ventaId;
        this.orden = orden;
    }

    public Long getId() { return id; }
    public Long getVentaId() { return ventaId; }
    public Integer getOrden() { return orden; }
    public BigDecimal getAlistado() { return alistado; }
    public void setAlistado(BigDecimal alistado) { this.alistado = alistado; }
}
