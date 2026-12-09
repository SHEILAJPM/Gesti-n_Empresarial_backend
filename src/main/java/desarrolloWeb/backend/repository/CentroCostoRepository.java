package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.CentroCosto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CentroCostoRepository extends JpaRepository<CentroCosto, Long> {
    Optional<CentroCosto> findByCodigo(String codigo);
    boolean existsByCodigo(String codigo);
    List<CentroCosto> findAllByOrderByCodigoAsc();
}
