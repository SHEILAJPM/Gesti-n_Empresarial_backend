package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "inventario_datos_personales")
public class InventarioDatosPersonales {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 60)
    private String tabla;

    @Column(name = "banco_datos", nullable = false, length = 120)
    private String bancoDatos;

    @Column(name = "campos_personales", nullable = false, length = 300)
    private String camposPersonales;

    @Column(name = "categoria_datos", nullable = false, length = 40)
    private String categoriaDatos;

    @Column(nullable = false, length = 250)
    private String finalidad;

    @Column(name = "base_legal", nullable = false, length = 250)
    private String baseLegal;

    @Column(name = "plazo_retencion_anios", nullable = false)
    private int plazoRetencionAnios;

    @Column(name = "requiere_cifrado", nullable = false)
    private boolean requiereCifrado = true;

    @Column(name = "responsable_area", nullable = false, length = 80)
    private String responsableArea;

    @Column(nullable = false)
    private boolean activo = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTabla() { return tabla; }
    public void setTabla(String tabla) { this.tabla = tabla; }
    public String getBancoDatos() { return bancoDatos; }
    public void setBancoDatos(String bancoDatos) { this.bancoDatos = bancoDatos; }
    public String getCamposPersonales() { return camposPersonales; }
    public void setCamposPersonales(String camposPersonales) { this.camposPersonales = camposPersonales; }
    public String getCategoriaDatos() { return categoriaDatos; }
    public void setCategoriaDatos(String categoriaDatos) { this.categoriaDatos = categoriaDatos; }
    public String getFinalidad() { return finalidad; }
    public void setFinalidad(String finalidad) { this.finalidad = finalidad; }
    public String getBaseLegal() { return baseLegal; }
    public void setBaseLegal(String baseLegal) { this.baseLegal = baseLegal; }
    public int getPlazoRetencionAnios() { return plazoRetencionAnios; }
    public void setPlazoRetencionAnios(int plazoRetencionAnios) { this.plazoRetencionAnios = plazoRetencionAnios; }
    public boolean isRequiereCifrado() { return requiereCifrado; }
    public void setRequiereCifrado(boolean requiereCifrado) { this.requiereCifrado = requiereCifrado; }
    public String getResponsableArea() { return responsableArea; }
    public void setResponsableArea(String responsableArea) { this.responsableArea = responsableArea; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
