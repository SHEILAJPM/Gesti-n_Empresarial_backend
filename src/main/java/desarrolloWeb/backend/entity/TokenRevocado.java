package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "tokens_revocados")
public class TokenRevocado {

    @Id
    @Column(length = 64)
    private String jti;

    @Column(nullable = false, length = 50)
    private String usuario;

    @Column(name = "expira_en", nullable = false)
    private LocalDateTime expiraEn;

    @Column(name = "revocado_en", nullable = false)
    private LocalDateTime revocadoEn;

    @Column(length = 100)
    private String motivo;

    public TokenRevocado() {}

    public TokenRevocado(String jti, String usuario, LocalDateTime expiraEn, LocalDateTime revocadoEn, String motivo) {
        this.jti = jti;
        this.usuario = usuario;
        this.expiraEn = expiraEn;
        this.revocadoEn = revocadoEn;
        this.motivo = motivo;
    }

    public String getJti() { return jti; }
    public String getUsuario() { return usuario; }
    public LocalDateTime getExpiraEn() { return expiraEn; }
    public LocalDateTime getRevocadoEn() { return revocadoEn; }
    public String getMotivo() { return motivo; }
}
