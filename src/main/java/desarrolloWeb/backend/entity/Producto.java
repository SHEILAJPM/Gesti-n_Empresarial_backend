package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;

/* Producto o servicio del catálogo. valorUnitario es el precio SIN IGV. */
@Entity
@Table(name = "productos")
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(nullable = false, unique = true, length = 30)
    private String codigo;

    @Column(nullable = false, length = 250)
    private String descripcion;

    // Catálogo 03 de SUNAT
    @Column(nullable = false, length = 3)
    private String unidad = "NIU";

    @Column(name = "valor_unitario", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorUnitario;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal stock = BigDecimal.ZERO;

    // Por debajo de este número se avisa «stock bajo»
    @Column(name = "stock_minimo", nullable = false, precision = 12, scale = 3)
    private BigDecimal stockMinimo = BigDecimal.ZERO;

    @Column(name = "costo_promedio_unitario", nullable = false, precision = 14, scale = 4)
    private BigDecimal costoPromedioUnitario = BigDecimal.ZERO;

    /* Los servicios no se almacenan */
    /* Código de barras de fábrica (EAN/UPC); null = la etiqueta usa el código interno */
    @Column(name = "codigo_barras", length = 30, unique = true)
    private String codigoBarras;

    public String getCodigoBarras() { return codigoBarras; }
    public void setCodigoBarras(String codigoBarras) { this.codigoBarras = codigoBarras; }

    public boolean manejaStock() {
        return !"ZZ".equals(unidad) && !"HUR".equals(unidad);
    }

    public BigDecimal getStock() { return stock; }
    public void setStock(BigDecimal stock) { this.stock = stock; }
    public BigDecimal getStockMinimo() { return stockMinimo; }
    public void setStockMinimo(BigDecimal stockMinimo) { this.stockMinimo = stockMinimo; }
    public BigDecimal getCostoPromedioUnitario() { return costoPromedioUnitario; }
    public void setCostoPromedioUnitario(BigDecimal costoPromedioUnitario) { this.costoPromedioUnitario = costoPromedioUnitario; }

    public Long getId() { return id; }
    public long getVersion() { return version; }
    public void setId(Long id) { this.id = id; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public String getUnidad() { return unidad; }
    public void setUnidad(String unidad) { this.unidad = unidad; }
    public BigDecimal getValorUnitario() { return valorUnitario; }
    public void setValorUnitario(BigDecimal valorUnitario) { this.valorUnitario = valorUnitario; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
