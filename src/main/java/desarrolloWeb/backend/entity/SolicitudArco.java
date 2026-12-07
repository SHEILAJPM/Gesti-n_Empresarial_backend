package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "solicitudes_arco")
public class SolicitudArco {

    public enum TipoDerecho {
        ACCESO, RECTIFICACION, CANCELACION, OPOSICION
    }

    public enum Estado {
        RECIBIDA, EN_EVALUACION, ATENDIDA, DENEGADA
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo_seguimiento", nullable = false, unique = true, length = 40)
    private String codigoSeguimiento;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_derecho", nullable = false, length = 20)
    private TipoDerecho tipoDerecho;

    @Column(name = "titular_tipo", nullable = false, length = 20)
    private String titularTipo;

    @Column(name = "titular_documento", nullable = false, length = 20)
    private String titularDocumento;

    @Column(name = "titular_nombre", nullable = false, length = 150)
    private String titularNombre;

    @Column(name = "correo_contacto", length = 255)
    private String correoContacto;

    @Column(name = "detalle_solicitud", nullable = false, length = 400)
    private String detalleSolicitud;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Estado estado = Estado.RECIBIDA;

    @Column(name = "fecha_solicitud", nullable = false)
    private LocalDate fechaSolicitud;

    @Column(name = "fecha_limite_respuesta", nullable = false)
    private LocalDate fechaLimiteRespuesta;

    @Column(length = 500)
    private String respuesta;

    @Column(name = "datos_exportados_json", columnDefinition = "TEXT")
    private String datosExportadosJson;

    @Column(name = "atendida_por", length = 50)
    private String atendidaPor;

    @Column(name = "atendida_en")
    private LocalDateTime atendidaEn;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCodigoSeguimiento() { return codigoSeguimiento; }
    public void setCodigoSeguimiento(String codigoSeguimiento) { this.codigoSeguimiento = codigoSeguimiento; }
    public TipoDerecho getTipoDerecho() { return tipoDerecho; }
    public void setTipoDerecho(TipoDerecho tipoDerecho) { this.tipoDerecho = tipoDerecho; }
    public String getTitularTipo() { return titularTipo; }
    public void setTitularTipo(String titularTipo) { this.titularTipo = titularTipo; }
    public String getTitularDocumento() { return titularDocumento; }
    public void setTitularDocumento(String titularDocumento) { this.titularDocumento = titularDocumento; }
    public String getTitularNombre() { return titularNombre; }
    public void setTitularNombre(String titularNombre) { this.titularNombre = titularNombre; }
    public String getCorreoContacto() { return correoContacto; }
    public void setCorreoContacto(String correoContacto) { this.correoContacto = correoContacto; }
    public String getDetalleSolicitud() { return detalleSolicitud; }
    public void setDetalleSolicitud(String detalleSolicitud) { this.detalleSolicitud = detalleSolicitud; }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
    public LocalDate getFechaSolicitud() { return fechaSolicitud; }
    public void setFechaSolicitud(LocalDate fechaSolicitud) { this.fechaSolicitud = fechaSolicitud; }
    public LocalDate getFechaLimiteRespuesta() { return fechaLimiteRespuesta; }
    public void setFechaLimiteRespuesta(LocalDate fechaLimiteRespuesta) { this.fechaLimiteRespuesta = fechaLimiteRespuesta; }
    public String getRespuesta() { return respuesta; }
    public void setRespuesta(String respuesta) { this.respuesta = respuesta; }
    public String getDatosExportadosJson() { return datosExportadosJson; }
    public void setDatosExportadosJson(String datosExportadosJson) { this.datosExportadosJson = datosExportadosJson; }
    public String getAtendidaPor() { return atendidaPor; }
    public void setAtendidaPor(String atendidaPor) { this.atendidaPor = atendidaPor; }
    public LocalDateTime getAtendidaEn() { return atendidaEn; }
    public void setAtendidaEn(LocalDateTime atendidaEn) { this.atendidaEn = atendidaEn; }
}
