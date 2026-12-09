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

/* Cuenta del Plan Contable General Empresarial (PCGE) parametrizable. */
@Entity
@Table(name = "plan_cuentas")
public class PlanCuenta {

    public enum TipoCuenta {
        ACTIVO, PASIVO, PATRIMONIO, INGRESO, GASTO, COSTO, ORDEN
    }

    public enum Naturaleza {
        DEUDORA, ACREEDORA
    }

    public enum RubroEeff {
        ACTIVO_CORRIENTE,
        ACTIVO_NO_CORRIENTE,
        PASIVO_CORRIENTE,
        PASIVO_NO_CORRIENTE,
        PATRIMONIO,
        INGRESOS_OPERATIVOS,
        COSTO_VENTAS,
        GASTOS_OPERATIVOS,
        OTROS_INGRESOS,
        OTROS_GASTOS,
        FLUJO_OPERATIVO,
        NA
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String codigo;

    @Column(nullable = false, length = 180)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoCuenta tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Naturaleza naturaleza;

    @Column(nullable = false)
    private int nivel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cuenta_padre_id")
    private PlanCuenta cuentaPadre;

    @Column(name = "acepta_movimiento", nullable = false)
    private boolean aceptaMovimiento = true;

    @Column(name = "requiere_centro_costo", nullable = false)
    private boolean requiereCentroCosto = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "rubro_eeff", nullable = false, length = 40)
    private RubroEeff rubroEeff = RubroEeff.NA;

    @Column(nullable = false)
    private boolean activo = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public TipoCuenta getTipo() { return tipo; }
    public void setTipo(TipoCuenta tipo) { this.tipo = tipo; }
    public Naturaleza getNaturaleza() { return naturaleza; }
    public void setNaturaleza(Naturaleza naturaleza) { this.naturaleza = naturaleza; }
    public int getNivel() { return nivel; }
    public void setNivel(int nivel) { this.nivel = nivel; }
    public PlanCuenta getCuentaPadre() { return cuentaPadre; }
    public void setCuentaPadre(PlanCuenta cuentaPadre) { this.cuentaPadre = cuentaPadre; }
    public boolean isAceptaMovimiento() { return aceptaMovimiento; }
    public void setAceptaMovimiento(boolean aceptaMovimiento) { this.aceptaMovimiento = aceptaMovimiento; }
    public boolean isRequiereCentroCosto() { return requiereCentroCosto; }
    public void setRequiereCentroCosto(boolean requiereCentroCosto) { this.requiereCentroCosto = requiereCentroCosto; }
    public RubroEeff getRubroEeff() { return rubroEeff; }
    public void setRubroEeff(RubroEeff rubroEeff) { this.rubroEeff = rubroEeff; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
