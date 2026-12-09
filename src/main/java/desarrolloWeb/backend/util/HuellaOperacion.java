package desarrolloWeb.backend.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Huella estable para operaciones POST distintas a la emisión de ventas. */
public final class HuellaOperacion {

    private HuellaOperacion() { }

    public static String calcular(Object... valores) {
        StringBuilder canonico = new StringBuilder("v1|");
        for (Object valor : valores) {
            String texto = valor == null ? null : String.valueOf(valor).trim();
            if (texto == null || texto.isEmpty()) canonico.append("~;");
            else canonico.append(texto.length()).append(':').append(texto).append(';');
        }
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(canonico.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("No se pudo calcular la huella de la solicitud", ex);
        }
    }
}
