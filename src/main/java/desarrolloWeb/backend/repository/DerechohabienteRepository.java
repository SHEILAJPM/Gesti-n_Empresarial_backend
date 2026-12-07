package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.Derechohabiente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DerechohabienteRepository extends JpaRepository<Derechohabiente, Long> {
    List<Derechohabiente> findByTrabajadorIdOrderByIdAsc(Long trabajadorId);
    List<Derechohabiente> findByTrabajadorIdAndVigenteTrue(Long trabajadorId);
    boolean existsByIdAndTrabajadorId(Long id, Long trabajadorId);
}
