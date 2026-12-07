package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "flujos_transfronterizos")
public class FlujoTransfronterizo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String codigo;

    @Column(name = "proveedor_servicio", nullable = false, length = 120)
    private String proveedorServicio;

    @Column(name = "pais_destino", nullable = false, length = 80)
    private String paisDestino;

    @Column(name = "ciudad_region", length = 80)
    private String ciudadRegion;

    @Column(nullable = false, length = 250)
    private String finalidad;

    @Column(name = "tablas_involucradas", nullable = false, length = 250)
    private String tablasInvolucradas;

    @Column(name = "garantias_legales", nullable = false, length = 300)
    private String garantiasLegales;

    @Column(name = "estado_autoridad", nullable = false, length = 60)
    private String estadoAutoridad;

    @Column(nullable = false)
    private boolean vigente = true;

    @Column(length = 300)
    private String observaciones;

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getProveedorServicio() { return proveedorServicio; }
    public void setProveedorServicio(String proveedorServicio) { this.proveedorServicio = proveedorServicio; }
    public String getPaisDestino() { return paisDestino; }
    public void setPaisDestino(String paisDestino) { this.paisDestino = paisDestino; }
    public String getCiudadRegion() { return ciudadRegion; }
    public void setCiudadRegion(String ciudadRegion) { this.ciudadRegion = ciudadRegion; }
    public String getFinalidad() { return finalidad; }
    public void setFinalidad(String finalidad) { this.finalidad = finalidad; }
    public String getTablasInvolucradas() { return tablasInvolucradas; }
    public void setTablasInvolucradas(String tablasInvolucradas) { this.tablasInvolucradas = tablasInvolucradas; }
    public String getGarantiasLegales() { return garantiasLegales; }
    public void setGarantiasLegales(String garantiasLegales) { this.garantiasLegales = garantiasLegales; }
    public String getEstadoAutoridad() { return estadoAutoridad; }
    public void setEstadoAutoridad(String estadoAutoridad) { this.estadoAutoridad = estadoAutoridad; }
    public boolean isVigente() { return vigente; }
    public void setVigente(boolean vigente) { this.vigente = vigente; }
    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
    public LocalDateTime getActualizadoEn() { return actualizadoEn; }
    public void setActualizadoEn(LocalDateTime actualizadoEn) { this.actualizadoEn = actualizadoEn; }
}
