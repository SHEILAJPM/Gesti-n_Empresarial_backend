package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/* Stock de un producto en un almacén. La suma de todos los almacenes es productos.stock. */
@Entity
@Table(name = "stock_almacen")
public class StockAlmacen {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "producto_id", nullable = false)
    private Long productoId;

    @Column(name = "almacen_id", nullable = false)
    private Long almacenId;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal stock = BigDecimal.ZERO;

    public StockAlmacen() {
    }

    public StockAlmacen(Long productoId, Long almacenId, BigDecimal stock) {
        this.productoId = productoId;
        this.almacenId = almacenId;
        this.stock = stock;
    }

    public Long getId() { return id; }
    public Long getProductoId() { return productoId; }
    public Long getAlmacenId() { return almacenId; }
    public BigDecimal getStock() { return stock; }
    public void setStock(BigDecimal stock) { this.stock = stock; }
}
