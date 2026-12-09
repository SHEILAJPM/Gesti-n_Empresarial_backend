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

@Entity
@Table(name = "periodo_contable",
        uniqueConstraints = @UniqueConstraint(name = "uk_periodo_contable", columnNames = {"anio", "mes"}))
public class PeriodoContable {

    public enum Estado {
        ABIERTO, CERRADO
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private int anio;

    @Column(nullable = false)
    private int mes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private Estado estado = Estado.ABIERTO;

    @Column(name = "cerrado_por", length = 50)
    private String cerradoPor;

    @Column(name = "cerrado_en")
    private LocalDateTime cerradoEn;

    @Column(name = "reabierto_por", length = 50)
    private String reabiertoPor;

    @Column(name = "reabierto_en")
    private LocalDateTime reabiertoEn;

    @Column(length = 300)
    private String observacion;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public int getAnio() { return anio; }
    public void setAnio(int anio) { this.anio = anio; }
    public int getMes() { return mes; }
    public void setMes(int mes) { this.mes = mes; }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
    public String getCerradoPor() { return cerradoPor; }
    public void setCerradoPor(String cerradoPor) { this.cerradoPor = cerradoPor; }
    public LocalDateTime getCerradoEn() { return cerradoEn; }
    public void setCerradoEn(LocalDateTime cerradoEn) { this.cerradoEn = cerradoEn; }
    public String getReabiertoPor() { return reabiertoPor; }
    public void setReabiertoPor(String reabiertoPor) { this.reabiertoPor = reabiertoPor; }
    public LocalDateTime getReabiertoEn() { return reabiertoEn; }
    public void setReabiertoEn(LocalDateTime reabiertoEn) { this.reabiertoEn = reabiertoEn; }
    public String getObservacion() { return observacion; }
    public void setObservacion(String observacion) { this.observacion = observacion; }
}
