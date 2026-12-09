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

@Entity
@Table(name = "regla_contable_linea")
public class ReglaContableLinea {

    public enum Lado {
        DEBE, HABER
    }

    public enum FormulaMonto {
        BASE, IGV, TOTAL, MONTO, COSTO
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "regla_id", nullable = false)
    private ReglaContable regla;

    @Column(nullable = false)
    private int orden;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private Lado lado;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_id", nullable = false)
    private PlanCuenta cuenta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "centro_costo_id")
    private CentroCosto centroCosto;

    @Enumerated(EnumType.STRING)
    @Column(name = "formula_monto", nullable = false, length = 20)
    private FormulaMonto formulaMonto;

    @Column(name = "glosa_plantilla", nullable = false, length = 200)
    private String glosaPlantilla;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ReglaContable getRegla() { return regla; }
    public void setRegla(ReglaContable regla) { this.regla = regla; }
    public int getOrden() { return orden; }
    public void setOrden(int orden) { this.orden = orden; }
    public Lado getLado() { return lado; }
    public void setLado(Lado lado) { this.lado = lado; }
    public PlanCuenta getCuenta() { return cuenta; }
    public void setCuenta(PlanCuenta cuenta) { this.cuenta = cuenta; }
    public CentroCosto getCentroCosto() { return centroCosto; }
    public void setCentroCosto(CentroCosto centroCosto) { this.centroCosto = centroCosto; }
    public FormulaMonto getFormulaMonto() { return formulaMonto; }
    public void setFormulaMonto(FormulaMonto formulaMonto) { this.formulaMonto = formulaMonto; }
    public String getGlosaPlantilla() { return glosaPlantilla; }
    public void setGlosaPlantilla(String glosaPlantilla) { this.glosaPlantilla = glosaPlantilla; }
}
