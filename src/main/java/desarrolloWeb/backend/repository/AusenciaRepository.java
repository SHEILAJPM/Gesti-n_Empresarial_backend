package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.Ausencia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface AusenciaRepository extends JpaRepository<Ausencia, Long> {

    List<Ausencia> findAllByOrderBySolicitadaEnDesc();

    List<Ausencia> findByTrabajadorIdOrderByDesdeDesc(Long trabajadorId);

    long countByEstado(Ausencia.Estado estado);

    /* Ausencias en ciertos estados que se cruzan con el rango [desde, hasta] */
    @Query("SELECT a FROM Ausencia a WHERE a.estado IN :estados AND a.desde <= :hasta AND a.hasta >= :desde")
    List<Ausencia> buscarEnRango(@Param("estados") Collection<Ausencia.Estado> estados,
                                 @Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    @Query("SELECT a FROM Ausencia a WHERE a.trabajadorId = :trabajadorId AND a.estado IN :estados "
            + "AND a.desde <= :hasta AND a.hasta >= :desde")
    List<Ausencia> buscarCruces(@Param("trabajadorId") Long trabajadorId,
                                @Param("estados") Collection<Ausencia.Estado> estados,
                                @Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    List<Ausencia> findByTrabajadorIdAndResueltaEnAfter(Long trabajadorId, LocalDateTime desde);
}
