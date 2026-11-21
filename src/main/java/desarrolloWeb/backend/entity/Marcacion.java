
package desarrolloWeb.backend.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "marcaciones")
public class Marcacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trabajador_id", nullable = false)
    private Long trabajadorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoMarcacion tipo;

    @Column(name = "fecha_hora", nullable = false)
    private LocalDateTime fechaHora;

    // RRHH o PORTAL
    @Column(nullable = false, length = 10)
    private String origen = "RRHH";

    @Column(precision = 10, scale = 7)
    private BigDecimal latitud;

    @Column(precision = 10, scale = 7)
    private BigDecimal longitud;

    @Column(name = "precision_metros", precision = 8, scale = 2)
    private BigDecimal precisionMetros;

    @Column(name = "distancia_metros", precision = 8, scale = 2)
    private BigDecimal distanciaMetros;

    public Marcacion() {
    }

    // Foto tomada al marcar desde el portal (las de RRHH no tienen)
    @Column(name = "foto_id")
    private Long fotoId;

    /* VERIFICADA: el rostro coincide (o la registró RRHH). PENDIENTE: RRHH debe revisarla; no cuenta hasta entonces.
       RECHAZADA: no era el trabajador; no cuenta. */
    @Column(nullable = false, length = 10)
    private String verificacion = "VERIFICADA";

    /* Distancia entre el rostro de la foto y el de referencia (menor = más parecido; < 0.5 se considera el mismo) */
    @Column(name = "distancia_facial", precision = 6, scale = 4)
    private BigDecimal distanciaFacial;

    @Column(name = "verificacion_motivo", length = 150)
    private String verificacionMotivo;

    @Column(name = "revisada_por", length = 50)
    private String revisadaPor;

    @Column(name = "revisada_en")
    private java.time.LocalDateTime revisadaEn;

    public boolean cuenta() { return "VERIFICADA".equals(verificacion); }
    public String getVerificacion() { return verificacion; }
    public void setVerificacion(String verificacion) { this.verificacion = verificacion; }
    public BigDecimal getDistanciaFacial() { return distanciaFacial; }
    public void setDistanciaFacial(BigDecimal distanciaFacial) { this.distanciaFacial = distanciaFacial; }
    public String getVerificacionMotivo() { return verificacionMotivo; }
    public void setVerificacionMotivo(String verificacionMotivo) { this.verificacionMotivo = verificacionMotivo; }
    public String getRevisadaPor() { return revisadaPor; }
    public void setRevisadaPor(String revisadaPor) { this.revisadaPor = revisadaPor; }
    public java.time.LocalDateTime getRevisadaEn() { return revisadaEn; }
    public void setRevisadaEn(java.time.LocalDateTime revisadaEn) { this.revisadaEn = revisadaEn; }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getTrabajadorId() {
        return trabajadorId;
    }

    public void setTrabajadorId(Long trabajadorId) {
        this.trabajadorId = trabajadorId;
    }

    public TipoMarcacion getTipo() {
        return tipo;
    }

    public void setTipo(TipoMarcacion tipo) {
        this.tipo = tipo;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public void setFechaHora(LocalDateTime fechaHora) {
        this.fechaHora = fechaHora;
    }

    public String getOrigen() {
        return origen;
    }

    public void setOrigen(String origen) {
        this.origen = origen;
    }

    public BigDecimal getLatitud() {
        return latitud;
    }

    public void setLatitud(BigDecimal latitud) {
        this.latitud = latitud;
    }

    public BigDecimal getLongitud() {
        return longitud;
    }

    public void setLongitud(BigDecimal longitud) {
        this.longitud = longitud;
    }

    public BigDecimal getPrecisionMetros() {
        return precisionMetros;
    }

    public void setPrecisionMetros(BigDecimal precisionMetros) {
        this.precisionMetros = precisionMetros;
    }

    public BigDecimal getDistanciaMetros() {
        return distanciaMetros;
    }

    public void setDistanciaMetros(BigDecimal distanciaMetros) {
        this.distanciaMetros = distanciaMetros;
    }

    public Long getFotoId() {
        return fotoId;
    }

    public void setFotoId(Long fotoId) {
        this.fotoId = fotoId;
    }
}
