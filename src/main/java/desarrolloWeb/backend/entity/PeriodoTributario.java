package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/* Estado tributario de un periodo mensual (ABIERTO, CONCILIADO o CERRADO) para SIRE y exportaciones. */
@Entity
@Table(name = "periodos_tributarios",
        uniqueConstraints = @UniqueConstraint(name = "uk_periodos_tributarios", columnNames = {"anio", "mes"}))
public class PeriodoTributario {

    public enum Estado {
        ABIERTO, CONCILIADO, CERRADO
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Integer anio;

    @Column(nullable = false)
    private Integer mes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private Estado estado = Estado.ABIERTO;

    @Column(name = "rvie_conciliado", nullable = false)
    private boolean rvieConciliado = false;

    @Column(name = "rce_conciliado", nullable = false)
    private boolean rceConciliado = false;

    @Column(name = "rvie_conciliado_en")
    private LocalDateTime rvieConciliadoEn;

    @Column(name = "rvie_conciliado_por", length = 50)
    private String rvieConciliadoPor;

    @Column(name = "rce_conciliado_en")
    private LocalDateTime rceConciliadoEn;

    @Column(name = "rce_conciliado_por", length = 50)
    private String rceConciliadoPor;

    @Column(name = "cerrado_en")
    private LocalDateTime cerradoEn;

    @Column(name = "cerrado_por", length = 50)
    private String cerradoPor;

    @Column(length = 300)
    private String observacion;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getAnio() { return anio; }
    public void setAnio(Integer anio) { this.anio = anio; }
    public Integer getMes() { return mes; }
    public void setMes(Integer mes) { this.mes = mes; }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
    public boolean isRvieConciliado() { return rvieConciliado; }
    public void setRvieConciliado(boolean rvieConciliado) { this.rvieConciliado = rvieConciliado; }
    public boolean isRceConciliado() { return rceConciliado; }
    public void setRceConciliado(boolean rceConciliado) { this.rceConciliado = rceConciliado; }
    public LocalDateTime getRvieConciliadoEn() { return rvieConciliadoEn; }
    public void setRvieConciliadoEn(LocalDateTime rvieConciliadoEn) { this.rvieConciliadoEn = rvieConciliadoEn; }
    public String getRvieConciliadoPor() { return rvieConciliadoPor; }
    public void setRvieConciliadoPor(String rvieConciliadoPor) { this.rvieConciliadoPor = rvieConciliadoPor; }
    public LocalDateTime getRceConciliadoEn() { return rceConciliadoEn; }
    public void setRceConciliadoEn(LocalDateTime rceConciliadoEn) { this.rceConciliadoEn = rceConciliadoEn; }
    public String getRceConciliadoPor() { return rceConciliadoPor; }
    public void setRceConciliadoPor(String rceConciliadoPor) { this.rceConciliadoPor = rceConciliadoPor; }
    public LocalDateTime getCerradoEn() { return cerradoEn; }
    public void setCerradoEn(LocalDateTime cerradoEn) { this.cerradoEn = cerradoEn; }
    public String getCerradoPor() { return cerradoPor; }
    public void setCerradoPor(String cerradoPor) { this.cerradoPor = cerradoPor; }
    public String getObservacion() { return observacion; }
    public void setObservacion(String observacion) { this.observacion = observacion; }
}
