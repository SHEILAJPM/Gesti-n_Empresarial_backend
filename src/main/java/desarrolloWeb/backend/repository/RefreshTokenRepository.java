package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByTokenHash(String tokenHash);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RefreshToken r WHERE r.tokenHash = :hash")
    Optional<RefreshToken> buscarParaActualizar(@Param("hash") String hash);
    List<RefreshToken> findByFamiliaIdAndRevocadoFalse(String familiaId);
    List<RefreshToken> findByUsuarioIdAndRevocadoFalse(Long usuarioId);
}
