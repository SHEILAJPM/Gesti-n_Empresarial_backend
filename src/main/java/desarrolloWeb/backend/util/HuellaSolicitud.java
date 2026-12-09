package desarrolloWeb.backend.util;

import desarrolloWeb.backend.dto.VentaRequest;
import desarrolloWeb.backend.entity.FormaPago;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/* Huella canónica del cuerpo de una venta para idempotencia. Se normaliza igual que el servicio (trim,
   mayúsculas en código/unidad, escalas de dinero) y se excluye numeroComprobante porque el servidor lo ignora.
   Así, reintentar exactamente la misma petición produce la misma huella y devuelve la venta ya creada. */
public final class HuellaSolicitud {

    private static final String VERSION = "v1";

    private HuellaSolicitud() {
    }

    public static String calcular(VentaRequest request) {
        StringBuilder canonico = new StringBuilder(VERSION).append('|');
        campo(canonico, "documento", request.documentoCliente());
        campo(canonico, "fecha", request.fecha());
        FormaPago forma = request.formaPago() == null ? FormaPago.CONTADO : request.formaPago();
        campo(canonico, "formaPago", forma.name());
        campo(canonico, "almacen", request.almacenId());
        campo(canonico, "observaciones", texto(request.observaciones()));

        List<VentaRequest.Item> items = request.items();
        if (items != null && !items.isEmpty()) {
            campo(canonico, "items", items.size());
            for (VentaRequest.Item item : items) {
                campo(canonico, "producto", item.productoId());
                campo(canonico, "codigo", codigo(item.codigo()));
                campo(canonico, "descripcion", texto(item.descripcion()));
                campo(canonico, "unidad", codigo(item.unidad()));
                campo(canonico, "cantidad", decimal(item.cantidad(), 3));
                campo(canonico, "valorUnitario", decimal(item.valorUnitario(), 2));
            }
        } else {
            // Sin líneas, la venta se arma con montoSinIgv (una línea genérica)
            campo(canonico, "montoSinIgv", decimal(request.montoSinIgv(), 2));
        }

        if (forma == FormaPago.CREDITO) {
            List<VentaRequest.Cuota> cuotas = request.cuotas() == null ? List.of() : request.cuotas();
            campo(canonico, "cuotas", cuotas.size());
            for (VentaRequest.Cuota cuota : cuotas) {
                campo(canonico, "vencimiento", cuota.fechaVencimiento());
                campo(canonico, "montoCuota", decimal(cuota.monto(), 2));
            }
        }

        return sha256(canonico.toString());
    }

    /* Formato con longitud para que ningún valor pueda confundirse con el separador */
    private static void campo(StringBuilder sb, String nombre, Object valor) {
        String texto = valor == null ? null : String.valueOf(valor);
        sb.append(nombre).append('=');
        if (texto == null) {
            sb.append('~');
        } else {
            sb.append(texto.length()).append(':').append(texto);
        }
        sb.append(';');
    }

    private static String texto(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.trim();
        return limpio.isEmpty() ? null : limpio;
    }

    private static String codigo(String valor) {
        String limpio = texto(valor);
        return limpio == null ? null : limpio.toUpperCase();
    }

    private static String decimal(BigDecimal valor, int escala) {
        return valor == null ? null : valor.setScale(escala, RoundingMode.HALF_UP).toPlainString();
    }

    private static String sha256(String texto) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("No se pudo calcular la huella de la solicitud", e);
        }
    }
}
