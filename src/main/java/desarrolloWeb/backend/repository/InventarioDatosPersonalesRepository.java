package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.InventarioDatosPersonales;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InventarioDatosPersonalesRepository extends JpaRepository<InventarioDatosPersonales, Long> {
    Optional<InventarioDatosPersonales> findByTabla(String tabla);
    List<InventarioDatosPersonales> findAllByOrderByTablaAsc();
}
