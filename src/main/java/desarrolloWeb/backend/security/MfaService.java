package desarrolloWeb.backend.security;

import desarrolloWeb.backend.entity.Usuario;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Base64;

/** TOTP RFC 6238 con secreto cifrado AES-GCM en reposo. */
@Service
public class MfaService {
    public record Inscripcion(String secreto, String uri) { }
    public record Estado(boolean habilitado) { }
    private static final String ALFABETO = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int VENTANA_SEGUNDOS = 30;
    private final UsuarioRepository usuarios;
    private final String claveCifrado;
    private final SecureRandom random = new SecureRandom();

    public MfaService(UsuarioRepository usuarios,
                      @Value("${seguridad.mfa.clave:${seguridad.jwt.secreto:}}") String claveCifrado) {
        this.usuarios = usuarios;
        this.claveCifrado = claveCifrado;
    }

    @Transactional(readOnly = true)
    public Estado estado(String username) { return new Estado(usuario(username).isMfaHabilitado()); }

    @Transactional
    public Inscripcion iniciar(String username) {
        Usuario usuario = usuario(username);
        if (usuario.isMfaHabilitado()) throw new IllegalStateException("MFA ya está habilitado para esta cuenta");
        byte[] bytes = new byte[20];
        random.nextBytes(bytes);
        String secreto = base32(bytes);
        usuario.setMfaSecretoPendiente(cifrar(secreto));
        usuario.setMfaSecretoPendienteHasta(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(10));
        String label = URLEncoder.encode("Gestión Empresarial:" + username, StandardCharsets.UTF_8);
        String issuer = URLEncoder.encode("Gestión Empresarial", StandardCharsets.UTF_8);
        return new Inscripcion(secreto, "otpauth://totp/" + label + "?secret=" + secreto + "&issuer=" + issuer
                + "&algorithm=SHA1&digits=6&period=" + VENTANA_SEGUNDOS);
    }

    @Transactional
    public void confirmar(String username, String codigo) {
        Usuario usuario = usuario(username);
        if (usuario.getMfaSecretoPendiente() == null || usuario.getMfaSecretoPendienteHasta() == null
                || usuario.getMfaSecretoPendienteHasta().isBefore(LocalDateTime.now(ZoneOffset.UTC))
                || !validar(descifrar(usuario.getMfaSecretoPendiente()), codigo)) {
            throw new IllegalArgumentException("El código MFA no es válido o la inscripción expiró; inicia de nuevo");
        }
        usuario.setMfaSecreto(usuario.getMfaSecretoPendiente());
        usuario.setMfaSecretoPendiente(null);
        usuario.setMfaSecretoPendienteHasta(null);
        usuario.setMfaHabilitado(true);
    }

    @Transactional(readOnly = true)
    public boolean validarLogin(Usuario usuario, String codigo) {
        return usuario.isMfaHabilitado() && usuario.getMfaSecreto() != null
                && validar(descifrar(usuario.getMfaSecreto()), codigo);
    }

    private Usuario usuario(String username) {
        return usuarios.findByUsername(username)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la cuenta"));
    }

    private boolean validar(String secreto, String codigo) {
        if (codigo == null || !codigo.matches("[0-9]{6}")) return false;
        long intervalo = Instant.now().getEpochSecond() / VENTANA_SEGUNDOS;
        byte[] entrada = codigo.getBytes(StandardCharsets.US_ASCII);
        for (long delta = -1; delta <= 1; delta++) {
            if (MessageDigest.isEqual(entrada, otp(secreto, intervalo + delta).getBytes(StandardCharsets.US_ASCII))) return true;
        }
        return false;
    }

    private static String otp(String secreto, long intervalo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(decodificarBase32(secreto), "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(intervalo).array());
            int offset = hash[hash.length - 1] & 0x0f;
            int binario = ((hash[offset] & 0x7f) << 24) | ((hash[offset + 1] & 0xff) << 16)
                    | ((hash[offset + 2] & 0xff) << 8) | (hash[offset + 3] & 0xff);
            return String.format(java.util.Locale.ROOT, "%06d", binario % 1_000_000);
        } catch (Exception ex) { throw new IllegalStateException("No se pudo validar el código MFA"); }
    }

    private String cifrar(String valor) {
        try {
            byte[] iv = new byte[12]; random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(claveAes(), "AES"), new GCMParameterSpec(128, iv));
            byte[] datos = cipher.doFinal(valor.getBytes(StandardCharsets.UTF_8));
            return "v1:" + Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + datos.length).put(iv).put(datos).array());
        } catch (Exception ex) { throw new IllegalStateException("No se pudo proteger el secreto MFA; configura seguridad.mfa.clave"); }
    }

    private String descifrar(String valor) {
        try {
            if (!valor.startsWith("v1:")) throw new IllegalStateException("Formato de secreto MFA desconocido");
            byte[] todo = Base64.getDecoder().decode(valor.substring(3));
            byte[] iv = Arrays.copyOfRange(todo, 0, 12);
            byte[] datos = Arrays.copyOfRange(todo, 12, todo.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(claveAes(), "AES"), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(datos), StandardCharsets.UTF_8);
        } catch (Exception ex) { throw new IllegalStateException("No se pudo leer el secreto MFA; verifica seguridad.mfa.clave"); }
    }

    private byte[] claveAes() throws Exception {
        if (claveCifrado == null || claveCifrado.length() < 32) throw new IllegalStateException("La clave MFA requiere al menos 32 caracteres");
        return Arrays.copyOf(MessageDigest.getInstance("SHA-256").digest(claveCifrado.getBytes(StandardCharsets.UTF_8)), 32);
    }

    private static String base32(byte[] bytes) {
        StringBuilder resultado = new StringBuilder(); int buffer = 0, bits = 0;
        for (byte b : bytes) { buffer = (buffer << 8) | (b & 0xff); bits += 8;
            while (bits >= 5) { resultado.append(ALFABETO.charAt((buffer >> (bits - 5)) & 31)); bits -= 5; }
        }
        if (bits > 0) resultado.append(ALFABETO.charAt((buffer << (5 - bits)) & 31));
        return resultado.toString();
    }

    private static byte[] decodificarBase32(String valor) {
        ByteBuffer salida = ByteBuffer.allocate(valor.length() * 5 / 8); int buffer = 0, bits = 0;
        for (char c : valor.toUpperCase(java.util.Locale.ROOT).toCharArray()) {
            int index = ALFABETO.indexOf(c); if (index < 0) throw new IllegalArgumentException("Secreto MFA inválido");
            buffer = (buffer << 5) | index; bits += 5;
            if (bits >= 8) { salida.put((byte) ((buffer >> (bits - 8)) & 0xff)); bits -= 8; }
        }
        return Arrays.copyOf(salida.array(), salida.position());
    }
}
