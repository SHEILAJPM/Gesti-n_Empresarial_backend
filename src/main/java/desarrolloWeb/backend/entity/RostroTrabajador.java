package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/* Rostro de referencia del trabajador para verificar quién marca la asistencia.
   Lo registra el propio trabajador con su consentimiento (dato biométrico, Ley 29733) y RRHH lo aprueba. */
@Entity
@Table(name = "rostros_trabajador")
public class RostroTrabajador {

    public enum Estado { PENDIENTE, APROBADO, RECHAZADO }

    @Id
    @Column(name = "trabajador_id")
    private Long trabajadorId;

    @Column(nullable = false)
    private byte[] foto;

    /* 128 números (JSON) que describen el rostro; se comparan por distancia euclidiana */
    @Column(nullable = false, length = 4000)
    private String descriptor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Estado estado = Estado.PENDIENTE;

    @Column(name = "consentimiento_en", nullable = false)
    private LocalDateTime consentimientoEn;

    @Column(name = "registrado_en", nullable = false)
    private LocalDateTime registradoEn;

    @Column(name = "revisado_por", length = 50)
    private String revisadoPor;

    @Column(name = "revisado_en")
    private LocalDateTime revisadoEn;

    @Column(name = "motivo_rechazo", length = 200)
    private String motivoRechazo;

    public Long getTrabajadorId() { return trabajadorId; }
    public void setTrabajadorId(Long trabajadorId) { this.trabajadorId = trabajadorId; }
    public byte[] getFoto() { return foto; }
    public void setFoto(byte[] foto) { this.foto = foto; }
    public String getDescriptor() { return descriptor; }
    public void setDescriptor(String descriptor) { this.descriptor = descriptor; }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
    public LocalDateTime getConsentimientoEn() { return consentimientoEn; }
    public void setConsentimientoEn(LocalDateTime consentimientoEn) { this.consentimientoEn = consentimientoEn; }
    public LocalDateTime getRegistradoEn() { return registradoEn; }
    public void setRegistradoEn(LocalDateTime registradoEn) { this.registradoEn = registradoEn; }
    public String getRevisadoPor() { return revisadoPor; }
    public void setRevisadoPor(String revisadoPor) { this.revisadoPor = revisadoPor; }
    public LocalDateTime getRevisadoEn() { return revisadoEn; }
    public void setRevisadoEn(LocalDateTime revisadoEn) { this.revisadoEn = revisadoEn; }
    public String getMotivoRechazo() { return motivoRechazo; }
    public void setMotivoRechazo(String motivoRechazo) { this.motivoRechazo = motivoRechazo; }
}
