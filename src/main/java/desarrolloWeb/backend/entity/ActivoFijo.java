package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "activos_fijos")
public class ActivoFijo {

    public enum Estado {
        ACTIVO, DEPRECIADO_TOTAL, BAJA
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String codigo;

    @Column(nullable = false, length = 150)
    private String nombre;

    @Column(length = 250)
    private String descripcion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tabla_depreciacion_id", nullable = false)
    private TablaDepreciacion tablaDepreciacion;

    @Column(name = "fecha_adquisicion", nullable = false)
    private LocalDate fechaAdquisicion;

    @Column(name = "fecha_inicio_uso", nullable = false)
    private LocalDate fechaInicioUso;

    @Column(name = "valor_adquisicion", nullable = false, precision = 14, scale = 2)
    private BigDecimal valorAdquisicion;

    @Column(name = "valor_residual", nullable = false, precision = 14, scale = 2)
    private BigDecimal valorResidual = BigDecimal.ZERO;

    @Column(name = "depreciacion_acumulada", nullable = false, precision = 14, scale = 2)
    private BigDecimal depreciacionAcumulada = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Estado estado = Estado.ACTIVO;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "centro_costo_id")
    private CentroCosto centroCosto;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_activo_id", nullable = false)
    private PlanCuenta cuentaActivo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_gasto_id", nullable = false)
    private PlanCuenta cuentaGasto;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_dep_acum_id", nullable = false)
    private PlanCuenta cuentaDepAcum;

    @Column(name = "creado_por", length = 50)
    private String creadoPor;

    @Column(name = "creado_en")
    private LocalDateTime creadoEn;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public TablaDepreciacion getTablaDepreciacion() { return tablaDepreciacion; }
    public void setTablaDepreciacion(TablaDepreciacion tablaDepreciacion) { this.tablaDepreciacion = tablaDepreciacion; }
    public LocalDate getFechaAdquisicion() { return fechaAdquisicion; }
    public void setFechaAdquisicion(LocalDate fechaAdquisicion) { this.fechaAdquisicion = fechaAdquisicion; }
    public LocalDate getFechaInicioUso() { return fechaInicioUso; }
    public void setFechaInicioUso(LocalDate fechaInicioUso) { this.fechaInicioUso = fechaInicioUso; }
    public BigDecimal getValorAdquisicion() { return valorAdquisicion; }
    public void setValorAdquisicion(BigDecimal valorAdquisicion) { this.valorAdquisicion = valorAdquisicion; }
    public BigDecimal getValorResidual() { return valorResidual; }
    public void setValorResidual(BigDecimal valorResidual) { this.valorResidual = valorResidual; }
    public BigDecimal getDepreciacionAcumulada() { return depreciacionAcumulada; }
    public void setDepreciacionAcumulada(BigDecimal depreciacionAcumulada) { this.depreciacionAcumulada = depreciacionAcumulada; }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
    public CentroCosto getCentroCosto() { return centroCosto; }
    public void setCentroCosto(CentroCosto centroCosto) { this.centroCosto = centroCosto; }
    public PlanCuenta getCuentaActivo() { return cuentaActivo; }
    public void setCuentaActivo(PlanCuenta cuentaActivo) { this.cuentaActivo = cuentaActivo; }
    public PlanCuenta getCuentaGasto() { return cuentaGasto; }
    public void setCuentaGasto(PlanCuenta cuentaGasto) { this.cuentaGasto = cuentaGasto; }
    public PlanCuenta getCuentaDepAcum() { return cuentaDepAcum; }
    public void setCuentaDepAcum(PlanCuenta cuentaDepAcum) { this.cuentaDepAcum = cuentaDepAcum; }
    public String getCreadoPor() { return creadoPor; }
    public void setCreadoPor(String creadoPor) { this.creadoPor = creadoPor; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public void setCreadoEn(LocalDateTime creadoEn) { this.creadoEn = creadoEn; }
}
