package desarrolloWeb.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import java.time.LocalDateTime;

/* Comunicación de baja de una venta anulada. Se guarda aparte del estado de emisión (ComprobanteSunat)
   para poder reintentar sin volver a emitir: si el proveedor está caído, la venta queda anulada y la baja
   en ERROR con su número de intentos, lista para el reintento manual o programado. */
@Embeddable
public class ComunicacionBaja {

    @Enumerated(EnumType.STRING)
    @Column(name = "baja_estado", nullable = false, length = 12)
    private EstadoBaja estado = EstadoBaja.NO_REQUERIDA;

    @Column(name = "baja_intentos", nullable = false)
    private int intentos = 0;

    @Column(name = "baja_fecha_ultimo_intento")
    private LocalDateTime fechaUltimoIntento;

    @Column(name = "baja_siguiente_intento")
    private LocalDateTime fechaSiguienteIntento;

    @Column(name = "baja_fecha_aceptacion")
    private LocalDateTime fechaAceptacion;

    @Column(name = "baja_mensaje", length = 500)
    private String mensaje;

    public EstadoBaja getEstado() {
        return estado;
    }

    public void setEstado(EstadoBaja estado) {
        this.estado = estado;
    }

    public int getIntentos() {
        return intentos;
    }

    public void setIntentos(int intentos) {
        this.intentos = intentos;
    }

    public LocalDateTime getFechaUltimoIntento() {
        return fechaUltimoIntento;
    }

    public void setFechaUltimoIntento(LocalDateTime fechaUltimoIntento) {
        this.fechaUltimoIntento = fechaUltimoIntento;
    }

    public LocalDateTime getFechaSiguienteIntento() { return fechaSiguienteIntento; }
    public void setFechaSiguienteIntento(LocalDateTime fechaSiguienteIntento) { this.fechaSiguienteIntento = fechaSiguienteIntento; }

    public LocalDateTime getFechaAceptacion() {
        return fechaAceptacion;
    }

    public void setFechaAceptacion(LocalDateTime fechaAceptacion) {
        this.fechaAceptacion = fechaAceptacion;
    }

    public String getMensaje() {
        return mensaje;
    }

    public void setMensaje(String mensaje) {
        this.mensaje = mensaje == null || mensaje.length() <= 500 ? mensaje : mensaje.substring(0, 497) + "...";
    }
}
