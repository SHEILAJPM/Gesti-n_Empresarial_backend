package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.AlistamientoLinea;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AlistamientoLineaRepository extends JpaRepository<AlistamientoLinea, Long> {

    List<AlistamientoLinea> findByVentaId(Long ventaId);

    Optional<AlistamientoLinea> findByVentaIdAndOrden(Long ventaId, Integer orden);
}
