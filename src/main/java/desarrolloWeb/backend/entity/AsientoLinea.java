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

import java.math.BigDecimal;

@Entity
@Table(name = "asiento_linea")
public class AsientoLinea {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asiento_id", nullable = false)
    private Asiento asiento;

    @Column(nullable = false)
    private int orden;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_id", nullable = false)
    private PlanCuenta cuenta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "centro_costo_id")
    private CentroCosto centroCosto;

    @Column(length = 250)
    private String glosa;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal debe = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal haber = BigDecimal.ZERO;

    @Column(name = "documento_tercero", length = 20)
    private String documentoTercero;

    @Column(name = "comprobante_ref", length = 40)
    private String comprobanteRef;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Asiento getAsiento() { return asiento; }
    public void setAsiento(Asiento asiento) { this.asiento = asiento; }
    public int getOrden() { return orden; }
    public void setOrden(int orden) { this.orden = orden; }
    public PlanCuenta getCuenta() { return cuenta; }
    public void setCuenta(PlanCuenta cuenta) { this.cuenta = cuenta; }
    public CentroCosto getCentroCosto() { return centroCosto; }
    public void setCentroCosto(CentroCosto centroCosto) { this.centroCosto = centroCosto; }
    public String getGlosa() { return glosa; }
    public void setGlosa(String glosa) { this.glosa = glosa; }
    public BigDecimal getDebe() { return debe; }
    public void setDebe(BigDecimal debe) { this.debe = debe; }
    public BigDecimal getHaber() { return haber; }
    public void setHaber(BigDecimal haber) { this.haber = haber; }
    public String getDocumentoTercero() { return documentoTercero; }
    public void setDocumentoTercero(String documentoTercero) { this.documentoTercero = documentoTercero; }
    public String getComprobanteRef() { return comprobanteRef; }
    public void setComprobanteRef(String comprobanteRef) { this.comprobanteRef = comprobanteRef; }
}
