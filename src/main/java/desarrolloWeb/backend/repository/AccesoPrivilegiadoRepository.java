package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.AccesoPrivilegiado;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AccesoPrivilegiadoRepository extends JpaRepository<AccesoPrivilegiado, Long> {
    List<AccesoPrivilegiado> findAllByOrderByFechaDescIdDesc(Pageable pageable);
}
