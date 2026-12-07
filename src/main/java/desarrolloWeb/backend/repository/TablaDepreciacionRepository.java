package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.TablaDepreciacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TablaDepreciacionRepository extends JpaRepository<TablaDepreciacion, Long> {
    Optional<TablaDepreciacion> findByCodigo(String codigo);
    List<TablaDepreciacion> findAllByOrderByCodigoAsc();
}
