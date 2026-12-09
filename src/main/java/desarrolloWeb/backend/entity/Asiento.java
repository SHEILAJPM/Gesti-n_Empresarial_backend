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

/* Asiento contable inmutable: una vez contabilizado no se edita ni elimina;
   cualquier corrección se realiza mediante un asiento de reverso. */
@Entity
@Table(name = "asiento")
public class Asiento {

    public enum Estado {
        CONTABILIZADO, REVERTIDO
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "numero_asiento", nullable = false, unique = true, length = 30)
    private String numeroAsiento;

    @Column(nullable = false)
    private LocalDate fecha;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "periodo_id", nullable = false)
    private PeriodoContable periodo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "diario_id", nullable = false)
    private Diario diario;

    @Column(nullable = false, length = 300)
    private String glosa;

    @Column(name = "origen_tipo", nullable = false, length = 30)
    private String origenTipo;

    @Column(name = "origen_id")
    private Long origenId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Estado estado = Estado.CONTABILIZADO;

    @Column(name = "reverso_de_id")
    private Long reversoDeId;

    @Column(nullable = false, length = 3)
    private String moneda = "PEN";

    @Column(name = "tipo_cambio", nullable = false, precision = 8, scale = 4)
    private BigDecimal tipoCambio = BigDecimal.ONE;

    @Column(name = "total_debe", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalDebe;

    @Column(name = "total_haber", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalHaber;

    @Column(name = "creado_por", nullable = false, length = 50)
    private String creadoPor;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @OneToMany(mappedBy = "asiento", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden ASC")
    private List<AsientoLinea> lineas = new ArrayList<>();

    public void agregarLinea(AsientoLinea linea) {
        linea.setAsiento(this);
        linea.setOrden(lineas.size() + 1);
        lineas.add(linea);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNumeroAsiento() { return numeroAsiento; }
    public void setNumeroAsiento(String numeroAsiento) { this.numeroAsiento = numeroAsiento; }
    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }
    public PeriodoContable getPeriodo() { return periodo; }
    public void setPeriodo(PeriodoContable periodo) { this.periodo = periodo; }
    public Diario getDiario() { return diario; }
    public void setDiario(Diario diario) { this.diario = diario; }
    public String getGlosa() { return glosa; }
    public void setGlosa(String glosa) { this.glosa = glosa; }
    public String getOrigenTipo() { return origenTipo; }
    public void setOrigenTipo(String origenTipo) { this.origenTipo = origenTipo; }
    public Long getOrigenId() { return origenId; }
    public void setOrigenId(Long origenId) { this.origenId = origenId; }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
    public Long getReversoDeId() { return reversoDeId; }
    public void setReversoDeId(Long reversoDeId) { this.reversoDeId = reversoDeId; }
    public String getMoneda() { return moneda; }
    public void setMoneda(String moneda) { this.moneda = moneda; }
    public BigDecimal getTipoCambio() { return tipoCambio; }
    public void setTipoCambio(BigDecimal tipoCambio) { this.tipoCambio = tipoCambio; }
    public BigDecimal getTotalDebe() { return totalDebe; }
    public void setTotalDebe(BigDecimal totalDebe) { this.totalDebe = totalDebe; }
    public BigDecimal getTotalHaber() { return totalHaber; }
    public void setTotalHaber(BigDecimal totalHaber) { this.totalHaber = totalHaber; }
    public String getCreadoPor() { return creadoPor; }
    public void setCreadoPor(String creadoPor) { this.creadoPor = creadoPor; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public void setCreadoEn(LocalDateTime creadoEn) { this.creadoEn = creadoEn; }
    public List<AsientoLinea> getLineas() { return lineas; }
}
