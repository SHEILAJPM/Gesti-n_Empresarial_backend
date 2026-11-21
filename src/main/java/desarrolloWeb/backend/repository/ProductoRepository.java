package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.Producto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);

    List<Producto> findAllByOrderByDescripcionAsc();

    java.util.Optional<Producto> findByCodigoBarras(String codigoBarras);

    java.util.Optional<Producto> findFirstByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoBarrasAndIdNot(String codigoBarras, Long id);

    boolean existsByCodigoBarras(String codigoBarras);
}
