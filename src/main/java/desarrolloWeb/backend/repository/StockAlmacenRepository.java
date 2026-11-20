package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.StockAlmacen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StockAlmacenRepository extends JpaRepository<StockAlmacen, Long> {

    Optional<StockAlmacen> findByProductoIdAndAlmacenId(Long productoId, Long almacenId);

    List<StockAlmacen> findByProductoId(Long productoId);

    List<StockAlmacen> findByAlmacenId(Long almacenId);

    boolean existsByProductoId(Long productoId);
}
