package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "trabajadores")
public class Trabajador {

    public static final String ACTIVO = "ACTIVO";
    public static final String CESADO = "CESADO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nombres;

    @Column(unique = true)
    private String documentoIdentidad;

    private String cargo;

    private String area;

    // ACTIVO o CESADO; al cesar se conserva el historial (asistencia, documentos, pagos)
    private String estado;

    @Column(name = "fecha_nacimiento")
    private LocalDate fechaNacimiento;

    @Column(length = 20)
    private String telefono;

    @Column(length = 120)
    private String correo;

    @Column(length = 200)
    private String direccion;

    @Column(name = "fecha_ingreso")
    private LocalDate fechaIngreso;

    @Column(precision = 12, scale = 2)
    private BigDecimal sueldo;

    // ONP o AFP
    @Column(name = "sistema_pension", length = 3)
    private String sistemaPension;

    @Column(length = 30)
    private String afp;

    @Column(length = 60)
    private String banco;

    @Column(name = "numero_cuenta", length = 30)
    private String numeroCuenta;

    @Column(name = "fecha_cese")
    private LocalDate fechaCese;

    @Column(name = "motivo_cese", length = 250)
    private String motivoCese;

    /* Turno propio; sin él se usa el horario de la sede */
    @Column(name = "hora_entrada")
    private LocalTime horaEntrada;

    @Column(name = "hora_salida")
    private LocalTime horaSalida;

    /* Sede donde marca y cuyo horario usa; null = la más cercana / la principal */
    @Column(name = "sede_id")
    private Long sedeId;

    /* Jornada semanal (5 o 6 días): define el récord vacacional (210 o 260 días efectivos) */
    @Column(name = "dias_por_semana", nullable = false)
    private Integer diasPorSemana = 5;

    @Column(name = "tipo_documento", length = 15) private String tipoDocumento;
    @Column(length = 60) private String nacionalidad;
    @Column(name = "regimen_laboral", length = 20) private String regimenLaboral;
    @Column(name = "tipo_contrato", length = 30) private String tipoContrato;
    @Column(name = "fin_contrato") private LocalDate finContrato;
    @Column(name = "categoria_ocupacional", length = 20) private String categoriaOcupacional;
    @Column(length = 12) private String cuspp;
    @Column(name = "tipo_comision_afp", length = 15) private String tipoComisionAfp;
    @Column(nullable = false) private boolean eps;
    @Column(nullable = false) private boolean sctr;
    @Column(length = 20) private String modalidad;
    @Column(nullable = false) private boolean discapacidad;
    @Column(name = "tipo_cuenta", length = 20) private String tipoCuenta;

    public String getTipoDocumento() { return tipoDocumento; }
    public void setTipoDocumento(String v) { tipoDocumento = v; }
    public String getNacionalidad() { return nacionalidad; }
    public void setNacionalidad(String v) { nacionalidad = v; }
    public String getRegimenLaboral() { return regimenLaboral; }
    public void setRegimenLaboral(String v) { regimenLaboral = v; }
    public String getTipoContrato() { return tipoContrato; }
    public void setTipoContrato(String v) { tipoContrato = v; }
    public LocalDate getFinContrato() { return finContrato; }
    public void setFinContrato(LocalDate v) { finContrato = v; }
    public String getCategoriaOcupacional() { return categoriaOcupacional; }
    public void setCategoriaOcupacional(String v) { categoriaOcupacional = v; }
    public String getCuspp() { return cuspp; }
    public void setCuspp(String v) { cuspp = v; }
    public String getTipoComisionAfp() { return tipoComisionAfp; }
    public void setTipoComisionAfp(String v) { tipoComisionAfp = v; }
    public boolean isEps() { return eps; }
    public void setEps(boolean v) { eps = v; }
    public boolean isSctr() { return sctr; }
    public void setSctr(boolean v) { sctr = v; }
    public String getModalidad() { return modalidad; }
    public void setModalidad(String v) { modalidad = v; }
    public boolean isDiscapacidad() { return discapacidad; }
    public void setDiscapacidad(boolean v) { discapacidad = v; }
    public String getTipoCuenta() { return tipoCuenta; }
    public void setTipoCuenta(String v) { tipoCuenta = v; }

    public Integer getDiasPorSemana() { return diasPorSemana; }
    public void setDiasPorSemana(Integer diasPorSemana) { this.diasPorSemana = diasPorSemana; }

    public Long getSedeId() { return sedeId; }
    public void setSedeId(Long sedeId) { this.sedeId = sedeId; }

    public LocalTime getHoraEntrada() { return horaEntrada; }
    public void setHoraEntrada(LocalTime horaEntrada) { this.horaEntrada = horaEntrada; }
    public LocalTime getHoraSalida() { return horaSalida; }
    public void setHoraSalida(LocalTime horaSalida) { this.horaSalida = horaSalida; }

    public Trabajador() {
    }

    public Trabajador(Long id, String nombres, String documentoIdentidad,
                      String cargo, String area, String estado) {
        this.id = id;
        this.nombres = nombres;
        this.documentoIdentidad = documentoIdentidad;
        this.cargo = cargo;
        this.area = area;
        this.estado = estado;
    }

    public boolean estaActivo() {
        return ACTIVO.equals(estado);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombres() {
        return nombres;
    }

    public void setNombres(String nombres) {
        this.nombres = nombres;
    }

    public String getDocumentoIdentidad() {
        return documentoIdentidad;
    }

    public void setDocumentoIdentidad(String documentoIdentidad) {
        this.documentoIdentidad = documentoIdentidad;
    }

    public String getCargo() {
        return cargo;
    }

    public void setCargo(String cargo) {
        this.cargo = cargo;
    }

    public String getArea() {
        return area;
    }

    public void setArea(String area) {
        this.area = area;
    }

    public String getEstado() {
        return estado;
    }

    public void setEstado(String estado) {
        this.estado = estado;
    }

    public LocalDate getFechaNacimiento() {
        return fechaNacimiento;
    }

    public void setFechaNacimiento(LocalDate fechaNacimiento) {
        this.fechaNacimiento = fechaNacimiento;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getCorreo() {
        return correo;
    }

    public void setCorreo(String correo) {
        this.correo = correo;
    }

    public String getDireccion() {
        return direccion;
    }

    public void setDireccion(String direccion) {
        this.direccion = direccion;
    }

    public LocalDate getFechaIngreso() {
        return fechaIngreso;
    }

    public void setFechaIngreso(LocalDate fechaIngreso) {
        this.fechaIngreso = fechaIngreso;
    }

    public BigDecimal getSueldo() {
        return sueldo;
    }

    public void setSueldo(BigDecimal sueldo) {
        this.sueldo = sueldo;
    }

    public String getSistemaPension() {
        return sistemaPension;
    }

    public void setSistemaPension(String sistemaPension) {
        this.sistemaPension = sistemaPension;
    }

    public String getAfp() {
        return afp;
    }

    public void setAfp(String afp) {
        this.afp = afp;
    }

    public String getBanco() {
        return banco;
    }

    public void setBanco(String banco) {
        this.banco = banco;
    }

    public String getNumeroCuenta() {
        return numeroCuenta;
    }

    public void setNumeroCuenta(String numeroCuenta) {
        this.numeroCuenta = numeroCuenta;
    }

    public LocalDate getFechaCese() {
        return fechaCese;
    }

    public void setFechaCese(LocalDate fechaCese) {
        this.fechaCese = fechaCese;
    }

    public String getMotivoCese() {
        return motivoCese;
    }

    public void setMotivoCese(String motivoCese) {
        this.motivoCese = motivoCese;
    }
}
