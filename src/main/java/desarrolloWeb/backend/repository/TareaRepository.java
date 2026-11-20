package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.Tarea;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface TareaRepository extends JpaRepository<Tarea, Long> {

    List<Tarea> findAllByOrderByCreadaEnDesc();

    List<Tarea> findByTrabajadorIdOrderByCreadaEnDesc(Long trabajadorId);

    long countByTrabajadorIdAndEstadoIn(Long trabajadorId, Collection<Tarea.Estado> estados);

    List<Tarea> findByCreadaPorAndEstadoAndCompletadaEnAfter(String creadaPor, Tarea.Estado estado, LocalDateTime desde);
}
