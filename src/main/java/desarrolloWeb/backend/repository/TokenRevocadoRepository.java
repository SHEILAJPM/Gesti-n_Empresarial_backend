package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.TokenRevocado;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface TokenRevocadoRepository extends JpaRepository<TokenRevocado, String> {
    boolean existsByJti(String jti);
    void deleteByExpiraEnBefore(LocalDateTime fecha);
}
