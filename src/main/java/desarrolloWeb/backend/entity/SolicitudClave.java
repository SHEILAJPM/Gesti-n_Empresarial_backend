package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/* Pedido de "olvidé mi contraseña": lo atiende el administrador poniendo una clave nueva */
@Entity
@Table(name = "solicitudes_clave")
public class SolicitudClave {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "solicitada_en", nullable = false)
    private LocalDateTime solicitadaEn;

    @Column(name = "atendida_en")
    private LocalDateTime atendidaEn;

    @Column(name = "atendida_por", length = 50)
    private String atendidaPor;

    public SolicitudClave() {
    }

    public SolicitudClave(Long usuarioId, LocalDateTime solicitadaEn) {
        this.usuarioId = usuarioId;
        this.solicitadaEn = solicitadaEn;
    }

    public void atender(String admin, LocalDateTime cuando) {
        this.atendidaPor = admin;
        this.atendidaEn = cuando;
    }

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public LocalDateTime getSolicitadaEn() { return solicitadaEn; }
    public LocalDateTime getAtendidaEn() { return atendidaEn; }
    public String getAtendidaPor() { return atendidaPor; }
}
