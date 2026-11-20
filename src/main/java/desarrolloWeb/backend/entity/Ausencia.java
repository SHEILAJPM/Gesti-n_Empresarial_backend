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

/* Vacaciones, descanso médico o permiso de un trabajador. Aprobada: esos días no cuentan como falta. */
@Entity
@Table(name = "ausencias")
public class Ausencia {

    public enum Tipo {
        VACACIONES("Vacaciones", true),
        DESCANSO_MEDICO("Descanso médico", true),
        PERMISO_CON_GOCE("Permiso con goce", true),
        PERMISO_SIN_GOCE("Permiso sin goce", false);

        private final String texto;
        private final boolean conGoce;

        Tipo(String texto, boolean conGoce) {
            this.texto = texto;
            this.conGoce = conGoce;
        }

        public String texto() { return texto; }

        /* Con goce: se paga aunque no trabaje. Sin goce: no es falta, pero ese día no se paga. */
        public boolean conGoce() { return conGoce; }
    }

    public enum Estado { PENDIENTE, APROBADA, RECHAZADA, ANULADA }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trabajador_id", nullable = false)
    private Long trabajadorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Tipo tipo;

    @Column(nullable = false)
    private LocalDate desde;

    @Column(nullable = false)
    private LocalDate hasta;

    @Column(length = 300)
    private String motivo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Estado estado = Estado.PENDIENTE;

    @Column(name = "solicitada_por", nullable = false, length = 50)
    private String solicitadaPor;

    @Column(name = "solicitada_en", nullable = false)
    private LocalDateTime solicitadaEn;

    @Column(name = "resuelta_por", length = 50)
    private String resueltaPor;

    @Column(name = "resuelta_en")
    private LocalDateTime resueltaEn;

    @Column(length = 300)
    private String comentario;

    /* Días calendario que abarca */
    public int dias() {
        return (int) (hasta.toEpochDay() - desde.toEpochDay()) + 1;
    }

    public boolean incluye(LocalDate dia) {
        return !dia.isBefore(desde) && !dia.isAfter(hasta);
    }

    public Long getId() { return id; }
    public Long getTrabajadorId() { return trabajadorId; }
    public void setTrabajadorId(Long trabajadorId) { this.trabajadorId = trabajadorId; }
    public Tipo getTipo() { return tipo; }
    public void setTipo(Tipo tipo) { this.tipo = tipo; }
    public LocalDate getDesde() { return desde; }
    public void setDesde(LocalDate desde) { this.desde = desde; }
    public LocalDate getHasta() { return hasta; }
    public void setHasta(LocalDate hasta) { this.hasta = hasta; }
    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
    public String getSolicitadaPor() { return solicitadaPor; }
    public void setSolicitadaPor(String solicitadaPor) { this.solicitadaPor = solicitadaPor; }
    public LocalDateTime getSolicitadaEn() { return solicitadaEn; }
    public void setSolicitadaEn(LocalDateTime solicitadaEn) { this.solicitadaEn = solicitadaEn; }
    public String getResueltaPor() { return resueltaPor; }
    public void setResueltaPor(String resueltaPor) { this.resueltaPor = resueltaPor; }
    public LocalDateTime getResueltaEn() { return resueltaEn; }
    public void setResueltaEn(LocalDateTime resueltaEn) { this.resueltaEn = resueltaEn; }
    public String getComentario() { return comentario; }
    public void setComentario(String comentario) { this.comentario = comentario; }
}
