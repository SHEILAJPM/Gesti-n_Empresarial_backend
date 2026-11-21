package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.RostroTrabajador;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RostroTrabajadorRepository extends JpaRepository<RostroTrabajador, Long> {

    List<RostroTrabajador> findByEstado(RostroTrabajador.Estado estado);

    long countByEstado(RostroTrabajador.Estado estado);
}
