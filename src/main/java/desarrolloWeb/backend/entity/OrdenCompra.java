package desarrolloWeb.backend.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/* Pedido al proveedor: se aprueba antes de comprar y, al llegar la mercadería con su factura, se recibe
   (eso registra la compra y el ingreso al almacén) */
@Entity
@Table(name = "ordenes_compra")
public class OrdenCompra {

    public enum Estado { PENDIENTE, APROBADA, RECIBIDA, ANULADA }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String numero;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "proveedor_id", nullable = false)
    private Proveedor proveedor;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "fecha_entrega")
    private LocalDate fechaEntrega;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Estado estado = Estado.PENDIENTE;

    @Column(length = 500)
    private String observaciones;

    @Column(name = "monto_sin_igv", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoSinIgv;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal igv;

    @Column(name = "monto_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal montoTotal;

    @Column(name = "tasa_aplicada", nullable = false, precision = 5, scale = 4)
    private BigDecimal tasaAplicada;

    @Column(name = "creada_por", nullable = false, length = 50)
    private String creadaPor;

    @Column(name = "creada_en", nullable = false)
    private LocalDateTime creadaEn;

    @Column(name = "aprobada_por", length = 50)
    private String aprobadaPor;

    @Column(name = "aprobada_en")
    private LocalDateTime aprobadaEn;

    @Column(name = "recibida_por", length = 50)
    private String recibidaPor;

    @Column(name = "recibida_en")
    private LocalDateTime recibidaEn;

    @Column(name = "compra_id")
    private Long compraId;

    @Column(name = "almacen_id")
    private Long almacenId;

    @OneToMany(mappedBy = "orden", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numeroLinea ASC")
    private List<OrdenCompraItem> items = new ArrayList<>();

    public void reemplazarItems(List<OrdenCompraItem> nuevos) {
        items.clear();
        int n = 1;
        for (OrdenCompraItem i : nuevos) {
            i.setOrden(this);
            i.setNumeroLinea(n++);
            items.add(i);
        }
    }

    public Long getId() { return id; }
    public String getNumero() { return numero; }
    public void setNumero(String numero) { this.numero = numero; }
    public Proveedor getProveedor() { return proveedor; }
    public void setProveedor(Proveedor proveedor) { this.proveedor = proveedor; }
    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }
    public LocalDate getFechaEntrega() { return fechaEntrega; }
    public void setFechaEntrega(LocalDate fechaEntrega) { this.fechaEntrega = fechaEntrega; }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
    public BigDecimal getMontoSinIgv() { return montoSinIgv; }
    public void setMontoSinIgv(BigDecimal montoSinIgv) { this.montoSinIgv = montoSinIgv; }
    public BigDecimal getIgv() { return igv; }
    public void setIgv(BigDecimal igv) { this.igv = igv; }
    public BigDecimal getMontoTotal() { return montoTotal; }
    public void setMontoTotal(BigDecimal montoTotal) { this.montoTotal = montoTotal; }
    public BigDecimal getTasaAplicada() { return tasaAplicada; }
    public void setTasaAplicada(BigDecimal tasaAplicada) { this.tasaAplicada = tasaAplicada; }
    public String getCreadaPor() { return creadaPor; }
    public void setCreadaPor(String creadaPor) { this.creadaPor = creadaPor; }
    public LocalDateTime getCreadaEn() { return creadaEn; }
    public void setCreadaEn(LocalDateTime creadaEn) { this.creadaEn = creadaEn; }
    public String getAprobadaPor() { return aprobadaPor; }
    public void setAprobadaPor(String aprobadaPor) { this.aprobadaPor = aprobadaPor; }
    public LocalDateTime getAprobadaEn() { return aprobadaEn; }
    public void setAprobadaEn(LocalDateTime aprobadaEn) { this.aprobadaEn = aprobadaEn; }
    public String getRecibidaPor() { return recibidaPor; }
    public void setRecibidaPor(String recibidaPor) { this.recibidaPor = recibidaPor; }
    public LocalDateTime getRecibidaEn() { return recibidaEn; }
    public void setRecibidaEn(LocalDateTime recibidaEn) { this.recibidaEn = recibidaEn; }
    public Long getCompraId() { return compraId; }
    public void setCompraId(Long compraId) { this.compraId = compraId; }
    public Long getAlmacenId() { return almacenId; }
    public void setAlmacenId(Long almacenId) { this.almacenId = almacenId; }
    public List<OrdenCompraItem> getItems() { return items; }
}
