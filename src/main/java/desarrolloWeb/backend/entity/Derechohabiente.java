package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "derechohabientes", uniqueConstraints =
        @UniqueConstraint(name = "uk_derechohabiente_trabajador_documento", columnNames = {"trabajador_id", "documento"}))
public class Derechohabiente {
    public enum Parentesco { HIJO, CONYUGE, CONVIVIENTE, OTRO }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "trabajador_id", nullable = false) private Long trabajadorId;
    @Column(nullable = false, length = 150) private String nombres;
    @Column(name = "tipo_documento", nullable = false, length = 15) private String tipoDocumento;
    @Column(nullable = false, length = 12) private String documento;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private Parentesco parentesco;
    @Column(name = "fecha_nacimiento") private LocalDate fechaNacimiento;
    @Column(nullable = false) private boolean estudiante;
    @Column(name = "genera_asignacion", nullable = false) private boolean generaAsignacion;
    @Column(nullable = false) private boolean vigente = true;
    @Column(name = "creado_en", nullable = false) private LocalDateTime creadoEn;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTrabajadorId() { return trabajadorId; }
    public void setTrabajadorId(Long trabajadorId) { this.trabajadorId = trabajadorId; }
    public String getNombres() { return nombres; }
    public void setNombres(String nombres) { this.nombres = nombres; }
    public String getTipoDocumento() { return tipoDocumento; }
    public void setTipoDocumento(String tipoDocumento) { this.tipoDocumento = tipoDocumento; }
    public String getDocumento() { return documento; }
    public void setDocumento(String documento) { this.documento = documento; }
    public Parentesco getParentesco() { return parentesco; }
    public void setParentesco(Parentesco parentesco) { this.parentesco = parentesco; }
    public LocalDate getFechaNacimiento() { return fechaNacimiento; }
    public void setFechaNacimiento(LocalDate fechaNacimiento) { this.fechaNacimiento = fechaNacimiento; }
    public boolean isEstudiante() { return estudiante; }
    public void setEstudiante(boolean estudiante) { this.estudiante = estudiante; }
    public boolean isGeneraAsignacion() { return generaAsignacion; }
    public void setGeneraAsignacion(boolean generaAsignacion) { this.generaAsignacion = generaAsignacion; }
    public boolean isVigente() { return vigente; }
    public void setVigente(boolean vigente) { this.vigente = vigente; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public void setCreadoEn(LocalDateTime creadoEn) { this.creadoEn = creadoEn; }
}
