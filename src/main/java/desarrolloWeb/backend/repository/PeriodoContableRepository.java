package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.PeriodoContable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface PeriodoContableRepository extends JpaRepository<PeriodoContable, Long> {
    Optional<PeriodoContable> findByAnioAndMes(int anio, int mes);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PeriodoContable p WHERE p.anio = :anio AND p.mes = :mes")
    Optional<PeriodoContable> buscarParaActualizar(@Param("anio") int anio, @Param("mes") int mes);
    List<PeriodoContable> findAllByOrderByAnioDescMesDesc();
}
