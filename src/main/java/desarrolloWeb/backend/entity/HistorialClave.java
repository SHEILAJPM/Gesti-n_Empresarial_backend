package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "historial_claves")
public class HistorialClave {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    public HistorialClave() {}

    public HistorialClave(Long usuarioId, String passwordHash, LocalDateTime creadoEn) {
        this.usuarioId = usuarioId;
        this.passwordHash = passwordHash;
        this.creadoEn = creadoEn;
    }

    public Long getId() { return id; }
    public Long getUsuarioId() { return usuarioId; }
    public String getPasswordHash() { return passwordHash; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
}
