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

import java.time.LocalDate;
import java.time.LocalDateTime;

/* Parámetros normativos configurables con rango de vigencia y fuente legal documentada. */
@Entity
@Table(name = "parametros_normativos",
        uniqueConstraints = @UniqueConstraint(name = "uk_parametros_normativos_cod_desde",
                columnNames = {"codigo", "vigente_desde"}))
public class ParametroNormativo {

    public enum Categoria {
        TRIBUTARIO, LABORAL, SIRE, PLE, SEGURIDAD, RETENCION, CONTABILIDAD, DEPRECIACION
    }

    public enum TipoDato {
        TEXTO, NUMERO, DECIMAL, BOOLEANO, FECHA, PERIODO
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String codigo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Categoria categoria;

    @Column(nullable = false, length = 100)
    private String valor;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_dato", nullable = false, length = 15)
    private TipoDato tipoDato;

    @Column(nullable = false, length = 300)
    private String descripcion;

    @Column(name = "vigente_desde", nullable = false)
    private LocalDate vigenteDesde;

    @Column(name = "vigente_hasta")
    private LocalDate vigenteHasta;

    @Column(name = "fuente_normativa", length = 250)
    private String fuenteNormativa;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "actualizado_por", length = 50)
    private String actualizadoPor;

    @Column(name = "actualizado_en")
    private LocalDateTime actualizadoEn;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public Categoria getCategoria() { return categoria; }
    public void setCategoria(Categoria categoria) { this.categoria = categoria; }
    public String getValor() { return valor; }
    public void setValor(String valor) { this.valor = valor; }
    public TipoDato getTipoDato() { return tipoDato; }
    public void setTipoDato(TipoDato tipoDato) { this.tipoDato = tipoDato; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public LocalDate getVigenteDesde() { return vigenteDesde; }
    public void setVigenteDesde(LocalDate vigenteDesde) { this.vigenteDesde = vigenteDesde; }
    public LocalDate getVigenteHasta() { return vigenteHasta; }
    public void setVigenteHasta(LocalDate vigenteHasta) { this.vigenteHasta = vigenteHasta; }
    public String getFuenteNormativa() { return fuenteNormativa; }
    public void setFuenteNormativa(String fuenteNormativa) { this.fuenteNormativa = fuenteNormativa; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public String getActualizadoPor() { return actualizadoPor; }
    public void setActualizadoPor(String actualizadoPor) { this.actualizadoPor = actualizadoPor; }
    public LocalDateTime getActualizadoEn() { return actualizadoEn; }
    public void setActualizadoEn(LocalDateTime actualizadoEn) { this.actualizadoEn = actualizadoEn; }
}
