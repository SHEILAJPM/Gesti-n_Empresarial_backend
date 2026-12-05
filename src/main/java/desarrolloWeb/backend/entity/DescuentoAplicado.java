package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.math.BigDecimal;

/* Monto de un descuento programado aplicado en una línea de la planilla */
@Embeddable
public class DescuentoAplicado {

    @Column(name = "descuento_id", nullable = false)
    private Long descuentoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private DescuentoProgramado.Tipo tipo;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    protected DescuentoAplicado() {
    }

    public DescuentoAplicado(Long descuentoId, DescuentoProgramado.Tipo tipo, BigDecimal monto) {
        this.descuentoId = descuentoId;
        this.tipo = tipo;
        this.monto = monto;
    }

    public Long getDescuentoId() { return descuentoId; }
    public DescuentoProgramado.Tipo getTipo() { return tipo; }
    public BigDecimal getMonto() { return monto; }
}
