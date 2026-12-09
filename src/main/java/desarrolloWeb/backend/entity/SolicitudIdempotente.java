package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/* Una Idempotency-Key ya procesada. Guarda la venta que produjo y la huella del cuerpo: si llega otra
   petición con la misma clave y el mismo cuerpo se devuelve esa venta; si el cuerpo cambió, se rechaza. */
@Entity
@Table(name = "solicitudes_idempotentes",
        uniqueConstraints = @UniqueConstraint(name = "uk_solicitudes_idempotentes",
                columnNames = {"usuario", "clave"}))
public class SolicitudIdempotente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String clave;

    @Column(nullable = false, length = 100)
    private String usuario;

    /* SHA-256 del cuerpo canónico (sin el número de comprobante, que el servidor ignora) */
    @Column(nullable = false, length = 64)
    private String huella;

    /* Se llena al terminar la venta; null mientras la solicitud está en proceso */
    @Column(name = "venta_id")
    private Long ventaId;

    @Column(name = "recurso_tipo", nullable = false, length = 20)
    private String recursoTipo = "VENTA";

    @Column(name = "recurso_id")
    private Long recursoId;

    @Column(name = "creada_en", nullable = false)
    private LocalDateTime creadaEn;

    @Column(name = "expira_en", nullable = false)
    private LocalDateTime expiraEn;

    public SolicitudIdempotente() {
    }

    public SolicitudIdempotente(String clave, String usuario, String huella, Long ventaId,
                                LocalDateTime creadaEn, LocalDateTime expiraEn) {
        this.clave = clave;
        this.usuario = usuario;
        this.huella = huella;
        this.ventaId = ventaId;
        this.recursoTipo = "VENTA";
        this.recursoId = ventaId;
        this.creadaEn = creadaEn;
        this.expiraEn = expiraEn;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getClave() {
        return clave;
    }

    public void setClave(String clave) {
        this.clave = clave;
    }

    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
    }

    public String getHuella() {
        return huella;
    }

    public void setHuella(String huella) {
        this.huella = huella;
    }

    public Long getVentaId() {
        return ventaId;
    }

    public String getRecursoTipo() { return recursoTipo; }
    public void setRecursoTipo(String recursoTipo) { this.recursoTipo = recursoTipo; }
    public Long getRecursoId() { return recursoId; }
    public void setRecursoId(Long recursoId) { this.recursoId = recursoId; }

    public void setVentaId(Long ventaId) {
        this.ventaId = ventaId;
    }

    public LocalDateTime getCreadaEn() {
        return creadaEn;
    }

    public void setCreadaEn(LocalDateTime creadaEn) {
        this.creadaEn = creadaEn;
    }

    public LocalDateTime getExpiraEn() {
        return expiraEn;
    }

    public void setExpiraEn(LocalDateTime expiraEn) {
        this.expiraEn = expiraEn;
    }
}
