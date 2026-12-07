package desarrolloWeb.backend.entity;

/* Estado de la comunicación de baja (anulación) de un comprobante ya aceptado por SUNAT.
   La venta se anula localmente aunque el proveedor falle; la baja queda pendiente o en error y se reintenta. */
public enum EstadoBaja {
    /* El comprobante no fue aceptado por SUNAT: no hay nada que dar de baja */
    NO_REQUERIDA,
    /* El proveedor recibió la baja y todavía no la confirma */
    PENDIENTE,
    /* SUNAT aceptó la baja */
    ACEPTADA,
    /* No se pudo enviar o el proveedor la rechazó: se puede reintentar */
    ERROR;

    public boolean requiereReintento() {
        return this == PENDIENTE || this == ERROR;
    }
}
