package desarrolloWeb.backend.security;

import desarrolloWeb.backend.entity.RefreshToken;
import desarrolloWeb.backend.entity.TokenRevocado;
import desarrolloWeb.backend.entity.Usuario;
import desarrolloWeb.backend.repository.RefreshTokenRepository;
import desarrolloWeb.backend.repository.TokenRevocadoRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.UUID;

/** Tokens opacos de refresco, de un solo uso, almacenados como hash y agrupados por familia. */
@Service
public class SesionTokenService {
    public record Rotacion(Usuario usuario, String refreshToken) { }
    private record Creado(RefreshToken entidad, String plano) { }
    public static final class RefreshReutilizadoException extends AccessDeniedException {
        public RefreshReutilizadoException() { super("El token de renovación ya fue usado; inicia sesión de nuevo"); }
    }
    private final RefreshTokenRepository refreshTokens;
    private final TokenRevocadoRepository revocados;
    private final desarrolloWeb.backend.repository.UsuarioRepository usuarios;
    private final SecureRandom random = new SecureRandom();

    public SesionTokenService(RefreshTokenRepository refreshTokens, TokenRevocadoRepository revocados,
                              desarrolloWeb.backend.repository.UsuarioRepository usuarios) {
        this.refreshTokens = refreshTokens; this.revocados = revocados; this.usuarios = usuarios;
    }

    @Transactional
    public String emitir(Usuario usuario) { return crear(usuario, UUID.randomUUID().toString()).plano(); }

    @Transactional(noRollbackFor = RefreshReutilizadoException.class)
    public Rotacion rotar(String tokenPlano) {
        String hash = hash(tokenPlano);
        RefreshToken actual = refreshTokens.buscarParaActualizar(hash).orElseThrow(() ->
                new AccessDeniedException("El token de renovación no es válido"));
        LocalDateTime ahora = LocalDateTime.now(ZoneOffset.UTC);
        if (actual.isRevocado() || !ahora.isBefore(actual.getExpiraEn())) {
            refreshTokens.findByFamiliaIdAndRevocadoFalse(actual.getFamiliaId()).forEach(r -> {
                r.setRevocado(true); r.setRevocadoEn(ahora); refreshTokens.save(r);
            });
            throw new RefreshReutilizadoException();
        }
        actual.setRevocado(true); actual.setRevocadoEn(ahora); refreshTokens.save(actual);
        Usuario usuario = usuarios.findById(actual.getUsuarioId()).filter(Usuario::isActivo)
                .orElseThrow(() -> new AccessDeniedException("La cuenta ya no está activa"));
        Creado nuevo = crear(usuario, actual.getFamiliaId());
        actual.setReemplazadoPorId(nuevo.entidad().getId()); refreshTokens.save(actual);
        return new Rotacion(usuario, nuevo.plano());
    }

    private Creado crear(Usuario usuario, String familia) {
        byte[] bytes = new byte[32]; random.nextBytes(bytes);
        String plano = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken token = new RefreshToken();
        token.setTokenHash(hash(plano)); token.setFamiliaId(familia); token.setUsuarioId(usuario.getId());
        token.setCreadoEn(LocalDateTime.now(ZoneOffset.UTC)); token.setExpiraEn(LocalDateTime.now(ZoneOffset.UTC).plusDays(14));
        token.setRevocado(false);
        return new Creado(refreshTokens.save(token), plano);
    }

    @Transactional
    public void revocarRefresh(String tokenPlano, Long usuarioId) {
        if (tokenPlano == null || tokenPlano.isBlank()) return;
        refreshTokens.findByTokenHash(hash(tokenPlano)).ifPresent(token -> {
            if (!token.getUsuarioId().equals(usuarioId)) throw new AccessDeniedException("El token no pertenece a esta cuenta");
            LocalDateTime ahora = LocalDateTime.now(ZoneOffset.UTC);
            refreshTokens.findByFamiliaIdAndRevocadoFalse(token.getFamiliaId()).forEach(r -> {
                r.setRevocado(true); r.setRevocadoEn(ahora); refreshTokens.save(r);
            });
        });
    }

    @Transactional
    public void revocarAccess(String jti, String usuario, LocalDateTime expiraEn) {
        if (jti == null || jti.isBlank() || revocados.existsByJti(jti)) return;
        revocados.save(new TokenRevocado(jti, usuario, expiraEn, LocalDateTime.now(ZoneOffset.UTC), "CIERRE_SESION"));
    }

    @Scheduled(cron = "0 25 4 * * *", zone = "UTC")
    @Transactional
    public void limpiarExpirados() {
        LocalDateTime ahora = LocalDateTime.now(ZoneOffset.UTC);
        refreshTokens.deleteAll(refreshTokens.findAll().stream().filter(t -> t.getExpiraEn().isBefore(ahora)).toList());
        revocados.deleteByExpiraEnBefore(ahora);
    }

    private static String hash(String token) {
        if (token == null || token.length() < 32 || token.length() > 128) throw new AccessDeniedException("El token de renovación no es válido");
        try { return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception ex) { throw new IllegalStateException("No se pudo validar el token"); }
    }
}
