package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/* Línea del extracto bancario. monto > 0: abono (entró dinero); < 0: cargo (salió).
   Conciliado = se identificó con un pago o un cobro del sistema, o se explicó a mano (comisión, ITF...). */
@Entity
@Table(name = "movimientos_bancarios")
public class MovimientoBancario {

    public enum Tipo { PAGO, COBRO, MANUAL }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false, length = 200)
    private String descripcion;

    @Column(length = 60)
    private String referencia;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    @Column(name = "importado_por", nullable = false, length = 50)
    private String importadoPor;

    @Column(name = "importado_en", nullable = false)
    private LocalDateTime importadoEn;

    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "conciliado_tipo", length = 10)
    private Tipo conciliadoTipo;

    @Column(name = "conciliado_id")
    private Long conciliadoId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "asiento_id")
    private Asiento asiento;

    @Column(name = "conciliado_por", length = 50)
    private String conciliadoPor;

    @Column(name = "conciliado_en")
    private LocalDateTime conciliadoEn;

    @Column(length = 200)
    private String nota;

    public boolean conciliado() {
        return conciliadoTipo != null;
    }

    public void conciliar(Tipo tipo, Long objetoId, String nota, String usuario, LocalDateTime cuando) {
        this.conciliadoTipo = tipo;
        this.conciliadoId = objetoId;
        this.nota = nota;
        this.conciliadoPor = usuario;
        this.conciliadoEn = cuando;
    }

    public void desconciliar() {
        conciliar(null, null, null, null, null);
    }

    public Long getId() { return id; }
    public LocalDate getFecha() { return fecha; }
    public void setFecha(LocalDate fecha) { this.fecha = fecha; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public String getReferencia() { return referencia; }
    public void setReferencia(String referencia) { this.referencia = referencia; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    public String getImportadoPor() { return importadoPor; }
    public void setImportadoPor(String importadoPor) { this.importadoPor = importadoPor; }
    public LocalDateTime getImportadoEn() { return importadoEn; }
    public void setImportadoEn(LocalDateTime importadoEn) { this.importadoEn = importadoEn; }
    public Tipo getConciliadoTipo() { return conciliadoTipo; }
    public Long getConciliadoId() { return conciliadoId; }
    public Asiento getAsiento() { return asiento; }
    public void setAsiento(Asiento asiento) { this.asiento = asiento; }
    public String getConciliadoPor() { return conciliadoPor; }
    public LocalDateTime getConciliadoEn() { return conciliadoEn; }
    public String getNota() { return nota; }
}
