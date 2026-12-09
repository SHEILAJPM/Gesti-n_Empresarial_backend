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

@Entity
@Table(name = "archivo_documental",
        uniqueConstraints = @UniqueConstraint(name = "uk_archivo_tipo_codigo", columnNames = {"tipo_documento", "codigo_documento"}))
public class ArchivoDocumental {

    public enum TipoDocumento {
        LIBRO_CONTABLE, COMPROBANTE_VENTA, COMPROBANTE_COMPRA, NOTA_CREDITO_DEBITO, PLANILLA, ACTIVO_FIJO
    }

    public enum Estado {
        VIGENTE, ARCHIVADO, EXPIRADO_PARA_PURGA
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_documento", nullable = false, length = 30)
    private TipoDocumento tipoDocumento;

    @Column(name = "referencia_id")
    private Long referenciaId;

    @Column(name = "codigo_documento", nullable = false, length = 80)
    private String codigoDocumento;

    @Column(name = "periodo_anio", nullable = false)
    private int periodoAnio;

    @Column(name = "periodo_mes", nullable = false)
    private int periodoMes;

    @Column(name = "fecha_documento", nullable = false)
    private LocalDate fechaDocumento;

    @Column(name = "retener_hasta", nullable = false)
    private LocalDate retenerHasta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private Estado estado = Estado.ARCHIVADO;

    @Column(name = "hash_sha256", nullable = false, length = 64)
    private String hashSha256;

    @Column(name = "resumen_json", columnDefinition = "TEXT")
    private String resumenJson;

    @Column(name = "archivado_por", nullable = false, length = 50)
    private String archivadoPor;

    @Column(name = "archivado_en", nullable = false)
    private LocalDateTime archivadoEn;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public TipoDocumento getTipoDocumento() { return tipoDocumento; }
    public void setTipoDocumento(TipoDocumento tipoDocumento) { this.tipoDocumento = tipoDocumento; }
    public Long getReferenciaId() { return referenciaId; }
    public void setReferenciaId(Long referenciaId) { this.referenciaId = referenciaId; }
    public String getCodigoDocumento() { return codigoDocumento; }
    public void setCodigoDocumento(String codigoDocumento) { this.codigoDocumento = codigoDocumento; }
    public int getPeriodoAnio() { return periodoAnio; }
    public void setPeriodoAnio(int periodoAnio) { this.periodoAnio = periodoAnio; }
    public int getPeriodoMes() { return periodoMes; }
    public void setPeriodoMes(int periodoMes) { this.periodoMes = periodoMes; }
    public LocalDate getFechaDocumento() { return fechaDocumento; }
    public void setFechaDocumento(LocalDate fechaDocumento) { this.fechaDocumento = fechaDocumento; }
    public LocalDate getRetenerHasta() { return retenerHasta; }
    public void setRetenerHasta(LocalDate retenerHasta) { this.retenerHasta = retenerHasta; }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
    public String getHashSha256() { return hashSha256; }
    public void setHashSha256(String hashSha256) { this.hashSha256 = hashSha256; }
    public String getResumenJson() { return resumenJson; }
    public void setResumenJson(String resumenJson) { this.resumenJson = resumenJson; }
    public String getArchivadoPor() { return archivadoPor; }
    public void setArchivadoPor(String archivadoPor) { this.archivadoPor = archivadoPor; }
    public LocalDateTime getArchivadoEn() { return archivadoEn; }
    public void setArchivadoEn(LocalDateTime archivadoEn) { this.archivadoEn = archivadoEn; }
}
