package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/* Certificado médico o CITT que sustenta una ausencia (obligatorio en el descanso médico) */
@Entity
@Table(name = "documentos_ausencia")
public class DocumentoAusencia {

    @Id
    @Column(name = "ausencia_id")
    private Long ausenciaId;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(nullable = false, length = 50)
    private String tipo;

    @Column(nullable = false)
    private byte[] contenido;

    @Column(name = "subido_en", nullable = false)
    private LocalDateTime subidoEn;

    public DocumentoAusencia() {
    }

    public DocumentoAusencia(Long ausenciaId, String nombre, String tipo, byte[] contenido, LocalDateTime subidoEn) {
        this.ausenciaId = ausenciaId;
        this.nombre = nombre;
        this.tipo = tipo;
        this.contenido = contenido;
        this.subidoEn = subidoEn;
    }

    public Long getAusenciaId() { return ausenciaId; }
    public String getNombre() { return nombre; }
    public String getTipo() { return tipo; }
    public byte[] getContenido() { return contenido; }
    public LocalDateTime getSubidoEn() { return subidoEn; }
}
