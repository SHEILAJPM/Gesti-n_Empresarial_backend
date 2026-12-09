package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.LotePagoBancarioDetalle;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LotePagoBancarioDetalleRepository extends JpaRepository<LotePagoBancarioDetalle, Long> {
    boolean existsByPago_Id(Long pagoId);
}
