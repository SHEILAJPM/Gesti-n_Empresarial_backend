package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.LotePagoBancario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LotePagoBancarioRepository extends JpaRepository<LotePagoBancario, Long> {
    List<LotePagoBancario> findAllByOrderByGeneradoEnDesc();
}
