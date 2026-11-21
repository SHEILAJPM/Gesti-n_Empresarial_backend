package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/* Alistamiento de un pedido por Almacén (escaneando cada producto). LISTO = completo, se puede despachar. */
@Entity
@Table(name = "alistamientos")
public class Alistamiento {

    public static final String EN_PROCESO = "EN_PROCESO";
    public static final String LISTO = "LISTO";

    @Id
    @Column(name = "venta_id")
    private Long ventaId;

    @Column(nullable = false, length = 10)
    private String estado = EN_PROCESO;

    @Column(name = "iniciado_por", nullable = false, length = 50)
    private String iniciadoPor;

    @Column(name = "iniciado_en", nullable = false)
    private LocalDateTime iniciadoEn;

    @Column(name = "terminado_por", length = 50)
    private String terminadoPor;

    @Column(name = "terminado_en")
    private LocalDateTime terminadoEn;

    @Column(length = 300)
    private String observacion;

    public Long getVentaId() { return ventaId; }
    public void setVentaId(Long ventaId) { this.ventaId = ventaId; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getIniciadoPor() { return iniciadoPor; }
    public void setIniciadoPor(String iniciadoPor) { this.iniciadoPor = iniciadoPor; }
    public LocalDateTime getIniciadoEn() { return iniciadoEn; }
    public void setIniciadoEn(LocalDateTime iniciadoEn) { this.iniciadoEn = iniciadoEn; }
    public String getTerminadoPor() { return terminadoPor; }
    public void setTerminadoPor(String terminadoPor) { this.terminadoPor = terminadoPor; }
    public LocalDateTime getTerminadoEn() { return terminadoEn; }
    public void setTerminadoEn(LocalDateTime terminadoEn) { this.terminadoEn = terminadoEn; }
    public String getObservacion() { return observacion; }
    public void setObservacion(String observacion) { this.observacion = observacion; }
}
