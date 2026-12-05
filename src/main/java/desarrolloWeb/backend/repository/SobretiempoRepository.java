package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.Sobretiempo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface SobretiempoRepository extends JpaRepository<Sobretiempo, Long> {

    List<Sobretiempo> findByFechaBetweenOrderByFechaDesc(LocalDate desde, LocalDate hasta);

    List<Sobretiempo> findByTrabajadorIdAndFechaBetween(Long trabajadorId, LocalDate desde, LocalDate hasta);

    boolean existsByTrabajadorIdAndFecha(Long trabajadorId, LocalDate fecha);
}
