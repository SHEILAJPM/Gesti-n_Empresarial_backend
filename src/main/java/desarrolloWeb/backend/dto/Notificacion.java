package desarrolloWeb.backend.dto;

/* Aviso para la campana de la barra superior.
   nivel: peligro (vencido, urgente) · alerta (por vencer, por revisar) · info (novedades)
   ruta: pantalla del frontend donde se atiende */
public record Notificacion(String codigo, String nivel, String titulo, String detalle, String ruta, int cantidad) {
}
