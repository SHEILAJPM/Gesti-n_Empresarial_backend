package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.FlujoTransfronterizo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FlujoTransfronterizoRepository extends JpaRepository<FlujoTransfronterizo, Long> {
    Optional<FlujoTransfronterizo> findByCodigo(String codigo);
    List<FlujoTransfronterizo> findAllByOrderByCodigoAsc();
}
