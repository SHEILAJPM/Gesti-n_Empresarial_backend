package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.PlanCuenta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlanCuentaRepository extends JpaRepository<PlanCuenta, Long> {
    Optional<PlanCuenta> findByCodigo(String codigo);
    boolean existsByCodigo(String codigo);
    List<PlanCuenta> findAllByOrderByCodigoAsc();
    List<PlanCuenta> findByActivoTrueOrderByCodigoAsc();
}
