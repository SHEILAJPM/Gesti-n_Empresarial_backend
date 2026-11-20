package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/* Una acción hecha por la API: quién, cuándo, qué (método y ruta) y si se pudo (código HTTP) */
@Entity
@Table(name = "bitacora")
public class RegistroBitacora {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @Column(length = 50)
    private String usuario;

    @Column(nullable = false, length = 7)
    private String metodo;

    @Column(nullable = false, length = 200)
    private String ruta;

    @Column(name = "estado_http", nullable = false)
    private Integer estadoHttp;

    @Column(length = 45)
    private String ip;

    public RegistroBitacora() {
    }

    public RegistroBitacora(LocalDateTime fecha, String usuario, String metodo, String ruta, int estadoHttp, String ip) {
        this.fecha = fecha;
        this.usuario = usuario;
        this.metodo = metodo;
        this.ruta = ruta;
        this.estadoHttp = estadoHttp;
        this.ip = ip;
    }

    public Long getId() { return id; }
    public LocalDateTime getFecha() { return fecha; }
    public String getUsuario() { return usuario; }
    public String getMetodo() { return metodo; }
    public String getRuta() { return ruta; }
    public Integer getEstadoHttp() { return estadoHttp; }
    public String getIp() { return ip; }
}
