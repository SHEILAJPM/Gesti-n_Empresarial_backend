package desarrolloWeb.backend.entity;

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
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/* Línea de detalle y resultado del cruce de una propuesta SIRE frente a los registros del sistema. */
@Entity
@Table(name = "sire_propuesta_items")
public class SirePropuestaItem {

    public enum EstadoComprobante {
        ACTIVO, ANULADO
    }

    public enum ResultadoCruce {
        COINCIDE, DIFERENCIA_MONTO, DIFERENCIA_ESTADO, SOLO_PROPUESTA, SOLO_SISTEMA
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "propuesta_id", nullable = false)
    private SirePropuesta propuesta;

    @Column(nullable = false)
    private Integer orden;

    @Column(name = "tipo_comprobante", nullable = false, length = 2)
    private String tipoComprobante;

    @Column(nullable = false, length = 10)
    private String serie;

    @Column(nullable = false, length = 20)
    private String numero;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDate fechaEmision;

    @Column(name = "tipo_doc_contraparte", nullable = false, length = 3)
    private String tipoDocContraparte;

    @Column(name = "documento_contraparte", nullable = false, length = 15)
    private String documentoContraparte;

    @Column(name = "razon_social", nullable = false, length = 150)
    private String razonSocial;

    @Column(name = "base_imponible", nullable = false, precision = 12, scale = 2)
    private BigDecimal baseImponible;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal igv;

    @Column(name = "otros_tributos", nullable = false, precision = 12, scale = 2)
    private BigDecimal otrosTributos = BigDecimal.ZERO;

    @Column(name = "importe_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal importeTotal;

    @Column(nullable = false, length = 3)
    private String moneda = "PEN";

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_comprobante", nullable = false, length = 15)
    private EstadoComprobante estadoComprobante;

    @Enumerated(EnumType.STRING)
    @Column(name = "resultado_cruce", nullable = false, length = 20)
    private ResultadoCruce resultadoCruce;

    @Column(name = "referencia_sistema_tipo", length = 15)
    private String referenciaSistemaTipo;

    @Column(name = "referencia_sistema_id")
    private Long referenciaSistemaId;

    @Column(name = "base_sistema", precision = 12, scale = 2)
    private BigDecimal baseSistema;

    @Column(name = "igv_sistema", precision = 12, scale = 2)
    private BigDecimal igvSistema;

    @Column(name = "total_sistema", precision = 12, scale = 2)
    private BigDecimal totalSistema;

    @Column(name = "detalle_diferencia", length = 300)
    private String detalleDiferencia;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public SirePropuesta getPropuesta() { return propuesta; }
    public void setPropuesta(SirePropuesta propuesta) { this.propuesta = propuesta; }
    public Integer getOrden() { return orden; }
    public void setOrden(Integer orden) { this.orden = orden; }
    public String getTipoComprobante() { return tipoComprobante; }
    public void setTipoComprobante(String tipoComprobante) { this.tipoComprobante = tipoComprobante; }
    public String getSerie() { return serie; }
    public void setSerie(String serie) { this.serie = serie; }
    public String getNumero() { return numero; }
    public void setNumero(String numero) { this.numero = numero; }
    public LocalDate getFechaEmision() { return fechaEmision; }
    public void setFechaEmision(LocalDate fechaEmision) { this.fechaEmision = fechaEmision; }
    public String getTipoDocContraparte() { return tipoDocContraparte; }
    public void setTipoDocContraparte(String tipoDocContraparte) { this.tipoDocContraparte = tipoDocContraparte; }
    public String getDocumentoContraparte() { return documentoContraparte; }
    public void setDocumentoContraparte(String documentoContraparte) { this.documentoContraparte = documentoContraparte; }
    public String getRazonSocial() { return razonSocial; }
    public void setRazonSocial(String razonSocial) { this.razonSocial = razonSocial; }
    public BigDecimal getBaseImponible() { return baseImponible; }
    public void setBaseImponible(BigDecimal baseImponible) { this.baseImponible = baseImponible; }
    public BigDecimal getIgv() { return igv; }
    public void setIgv(BigDecimal igv) { this.igv = igv; }
    public BigDecimal getOtrosTributos() { return otrosTributos; }
    public void setOtrosTributos(BigDecimal otrosTributos) { this.otrosTributos = otrosTributos; }
    public BigDecimal getImporteTotal() { return importeTotal; }
    public void setImporteTotal(BigDecimal importeTotal) { this.importeTotal = importeTotal; }
    public String getMoneda() { return moneda; }
    public void setMoneda(String moneda) { this.moneda = moneda; }
    public EstadoComprobante getEstadoComprobante() { return estadoComprobante; }
    public void setEstadoComprobante(EstadoComprobante estadoComprobante) { this.estadoComprobante = estadoComprobante; }
    public ResultadoCruce getResultadoCruce() { return resultadoCruce; }
    public void setResultadoCruce(ResultadoCruce resultadoCruce) { this.resultadoCruce = resultadoCruce; }
    public String getReferenciaSistemaTipo() { return referenciaSistemaTipo; }
    public void setReferenciaSistemaTipo(String referenciaSistemaTipo) { this.referenciaSistemaTipo = referenciaSistemaTipo; }
    public Long getReferenciaSistemaId() { return referenciaSistemaId; }
    public void setReferenciaSistemaId(Long referenciaSistemaId) { this.referenciaSistemaId = referenciaSistemaId; }
    public BigDecimal getBaseSistema() { return baseSistema; }
    public void setBaseSistema(BigDecimal baseSistema) { this.baseSistema = baseSistema; }
    public BigDecimal getIgvSistema() { return igvSistema; }
    public void setIgvSistema(BigDecimal igvSistema) { this.igvSistema = igvSistema; }
    public BigDecimal getTotalSistema() { return totalSistema; }
    public void setTotalSistema(BigDecimal totalSistema) { this.totalSistema = totalSistema; }
    public String getDetalleDiferencia() { return detalleDiferencia; }
    public void setDetalleDiferencia(String detalleDiferencia) { this.detalleDiferencia = detalleDiferencia; }
}
