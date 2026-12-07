package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.Diario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DiarioRepository extends JpaRepository<Diario, Long> {
    Optional<Diario> findByCodigo(String codigo);
    List<Diario> findAllByOrderByCodigoAsc();
}
