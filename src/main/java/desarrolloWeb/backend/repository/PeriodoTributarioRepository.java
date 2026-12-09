package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.PeriodoTributario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PeriodoTributarioRepository extends JpaRepository<PeriodoTributario, Long> {

    Optional<PeriodoTributario> findByAnioAndMes(Integer anio, Integer mes);

    List<PeriodoTributario> findAllByOrderByAnioDescMesDesc();
}
