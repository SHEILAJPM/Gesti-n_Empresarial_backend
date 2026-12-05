package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.DescuentoProgramado;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DescuentoProgramadoRepository extends JpaRepository<DescuentoProgramado, Long> {

    List<DescuentoProgramado> findAllByOrderByRegistradoEnDesc();

    List<DescuentoProgramado> findByTrabajadorIdAndActivoTrue(Long trabajadorId);
}
