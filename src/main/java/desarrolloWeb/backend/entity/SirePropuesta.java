package desarrolloWeb.backend.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/* Propuesta del SIRE (RVIE o RCE) comparada contra los registros del sistema. */
@Entity
@Table(name = "sire_propuestas")
public class SirePropuesta {

    public enum Registro {
        RVIE, RCE
    }

    public enum Origen {
        SISTEMA, IMPORTADA, API_SUNAT
    }

    public enum Estado {
        GENERADA, COMPARADA, CONCILIADA, REEMPLAZADA
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Integer anio;

    @Column(nullable = false)
    private Integer mes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 4)
    private Registro registro;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private Origen origen;

    @Column(length = 60)
    private String ticket;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private Estado estado;

    @Column(name = "total_propuesta", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalPropuesta = BigDecimal.ZERO;

    @Column(name = "total_sistema", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalSistema = BigDecimal.ZERO;

    @Column(name = "cantidad_propuesta", nullable = false)
    private int cantidadPropuesta;

    @Column(name = "cantidad_sistema", nullable = false)
    private int cantidadSistema;

    @Column(name = "cantidad_diferencias", nullable = false)
    private int cantidadDiferencias;

    @Column(name = "generada_por", nullable = false, length = 50)
    private String generadaPor;

    @Column(name = "generada_en", nullable = false)
    private LocalDateTime generadaEn;

    @Column(name = "conciliada_por", length = 50)
    private String conciliadaPor;

    @Column(name = "conciliada_en")
    private LocalDateTime conciliadaEn;

    @OneToMany(mappedBy = "propuesta", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden ASC")
    private List<SirePropuestaItem> items = new ArrayList<>();

    public void agregarItem(SirePropuestaItem item) {
        item.setPropuesta(this);
        item.setOrden(items.size() + 1);
        items.add(item);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getAnio() { return anio; }
    public void setAnio(Integer anio) { this.anio = anio; }
    public Integer getMes() { return mes; }
    public void setMes(Integer mes) { this.mes = mes; }
    public Registro getRegistro() { return registro; }
    public void setRegistro(Registro registro) { this.registro = registro; }
    public Origen getOrigen() { return origen; }
    public void setOrigen(Origen origen) { this.origen = origen; }
    public String getTicket() { return ticket; }
    public void setTicket(String ticket) { this.ticket = ticket; }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
    public BigDecimal getTotalPropuesta() { return totalPropuesta; }
    public void setTotalPropuesta(BigDecimal totalPropuesta) { this.totalPropuesta = totalPropuesta; }
    public BigDecimal getTotalSistema() { return totalSistema; }
    public void setTotalSistema(BigDecimal totalSistema) { this.totalSistema = totalSistema; }
    public int getCantidadPropuesta() { return cantidadPropuesta; }
    public void setCantidadPropuesta(int cantidadPropuesta) { this.cantidadPropuesta = cantidadPropuesta; }
    public int getCantidadSistema() { return cantidadSistema; }
    public void setCantidadSistema(int cantidadSistema) { this.cantidadSistema = cantidadSistema; }
    public int getCantidadDiferencias() { return cantidadDiferencias; }
    public void setCantidadDiferencias(int cantidadDiferencias) { this.cantidadDiferencias = cantidadDiferencias; }
    public String getGeneradaPor() { return generadaPor; }
    public void setGeneradaPor(String generadaPor) { this.generadaPor = generadaPor; }
    public LocalDateTime getGeneradaEn() { return generadaEn; }
    public void setGeneradaEn(LocalDateTime generadaEn) { this.generadaEn = generadaEn; }
    public String getConciliadaPor() { return conciliadaPor; }
    public void setConciliadaPor(String conciliadaPor) { this.conciliadaPor = conciliadaPor; }
    public LocalDateTime getConciliadaEn() { return conciliadaEn; }
    public void setConciliadaEn(LocalDateTime conciliadaEn) { this.conciliadaEn = conciliadaEn; }
    public List<SirePropuestaItem> getItems() { return items; }
}
