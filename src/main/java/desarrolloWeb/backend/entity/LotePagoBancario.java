package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "lotes_pago_bancario")
public class LotePagoBancario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo_lote", nullable = false, unique = true, length = 40)
    private String codigoLote;

    @Column(nullable = false, length = 20)
    private String banco;

    @Column(name = "cuenta_cargo", nullable = false, length = 40)
    private String cuentaCargo;

    @Column(name = "fecha_proceso", nullable = false)
    private LocalDate fechaProceso;

    @Column(name = "cantidad_pagos", nullable = false)
    private int cantidadPagos;

    @Column(name = "monto_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal montoTotal;

    @Column(name = "nombre_archivo", nullable = false, length = 120)
    private String nombreArchivo;

    @Column(name = "contenido_txt", nullable = false, columnDefinition = "TEXT")
    private String contenidoTxt;

    @Column(name = "generado_por", nullable = false, length = 50)
    private String generadoPor;

    @Column(name = "generado_en", nullable = false)
    private LocalDateTime generadoEn;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCodigoLote() { return codigoLote; }
    public void setCodigoLote(String codigoLote) { this.codigoLote = codigoLote; }
    public String getBanco() { return banco; }
    public void setBanco(String banco) { this.banco = banco; }
    public String getCuentaCargo() { return cuentaCargo; }
    public void setCuentaCargo(String cuentaCargo) { this.cuentaCargo = cuentaCargo; }
    public LocalDate getFechaProceso() { return fechaProceso; }
    public void setFechaProceso(LocalDate fechaProceso) { this.fechaProceso = fechaProceso; }
    public int getCantidadPagos() { return cantidadPagos; }
    public void setCantidadPagos(int cantidadPagos) { this.cantidadPagos = cantidadPagos; }
    public BigDecimal getMontoTotal() { return montoTotal; }
    public void setMontoTotal(BigDecimal montoTotal) { this.montoTotal = montoTotal; }
    public String getNombreArchivo() { return nombreArchivo; }
    public void setNombreArchivo(String nombreArchivo) { this.nombreArchivo = nombreArchivo; }
    public String getContenidoTxt() { return contenidoTxt; }
    public void setContenidoTxt(String contenidoTxt) { this.contenidoTxt = contenidoTxt; }
    public String getGeneradoPor() { return generadoPor; }
    public void setGeneradoPor(String generadoPor) { this.generadoPor = generadoPor; }
    public LocalDateTime getGeneradoEn() { return generadoEn; }
    public void setGeneradoEn(LocalDateTime generadoEn) { this.generadoEn = generadoEn; }
}
