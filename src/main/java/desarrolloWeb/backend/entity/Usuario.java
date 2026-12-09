package desarrolloWeb.backend.entity;

import java.time.LocalDateTime;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "usuarios")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    // Siempre cifrada con BCrypt
    @Column(nullable = false, length = 100)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Rol rol;

    @Column(nullable = false)
    private boolean activo = true;

    // Ficha del trabajador a la que pertenece esta cuenta (obligatoria para TRABAJADOR, VENDEDOR y ALMACEN)
    @Column(name = "trabajador_id", unique = true)
    private Long trabajadorId;

    // Último cambio de contraseña (UTC, al segundo): invalida los tokens emitidos antes
    @Column(name = "clave_cambiada_en")
    private LocalDateTime claveCambiadaEn;

    @Column(name = "mfa_habilitado", nullable = false)
    private boolean mfaHabilitado;
    @Column(name = "mfa_secreto", length = 255)
    private String mfaSecreto;
    @Column(name = "mfa_secreto_pendiente", length = 255)
    private String mfaSecretoPendiente;
    @Column(name = "mfa_secreto_pendiente_hasta")
    private LocalDateTime mfaSecretoPendienteHasta;

    public Usuario() {
    }

    public Usuario(String username, String password, Rol rol) {
        this.username = username;
        this.password = password;
        this.rol = rol;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Rol getRol() {
        return rol;
    }

    public void setRol(Rol rol) {
        this.rol = rol;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public Long getTrabajadorId() {
        return trabajadorId;
    }

    public void setTrabajadorId(Long trabajadorId) {
        this.trabajadorId = trabajadorId;
    }

    public LocalDateTime getClaveCambiadaEn() {
        return claveCambiadaEn;
    }

    public void setClaveCambiadaEn(LocalDateTime claveCambiadaEn) {
        this.claveCambiadaEn = claveCambiadaEn;
    }

    public boolean isMfaHabilitado() { return mfaHabilitado; }
    public void setMfaHabilitado(boolean mfaHabilitado) { this.mfaHabilitado = mfaHabilitado; }
    public String getMfaSecreto() { return mfaSecreto; }
    public void setMfaSecreto(String mfaSecreto) { this.mfaSecreto = mfaSecreto; }
    public String getMfaSecretoPendiente() { return mfaSecretoPendiente; }
    public void setMfaSecretoPendiente(String mfaSecretoPendiente) { this.mfaSecretoPendiente = mfaSecretoPendiente; }
    public LocalDateTime getMfaSecretoPendienteHasta() { return mfaSecretoPendienteHasta; }
    public void setMfaSecretoPendienteHasta(LocalDateTime mfaSecretoPendienteHasta) { this.mfaSecretoPendienteHasta = mfaSecretoPendienteHasta; }
}
