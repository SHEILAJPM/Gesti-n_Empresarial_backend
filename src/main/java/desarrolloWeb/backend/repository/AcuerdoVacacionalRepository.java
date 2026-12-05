package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.AcuerdoVacacional;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface AcuerdoVacacionalRepository extends JpaRepository<AcuerdoVacacional, Long> {

    List<AcuerdoVacacional> findAllByOrderByRegistradoEnDesc();

    List<AcuerdoVacacional> findByTrabajadorIdAndAnuladoFalse(Long trabajadorId);

    List<AcuerdoVacacional> findByTrabajadorIdAndAnuladoFalseAndFechaPagoBetween(Long trabajadorId, LocalDate desde, LocalDate hasta);
}
