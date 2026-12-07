package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.Asiento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AsientoRepository extends JpaRepository<Asiento, Long> {

    boolean existsByOrigenTipoAndOrigenId(String origenTipo, Long origenId);

    boolean existsByReversoDeId(Long reversoDeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Asiento a WHERE a.id = :id")
    Optional<Asiento> buscarParaActualizar(@Param("id") Long id);

    Optional<Asiento> findFirstByOrigenTipoAndOrigenIdOrderByIdAsc(String origenTipo, Long origenId);

    long countByPeriodoId(Long periodoId);

    @Query("""
            SELECT DISTINCT a FROM Asiento a
            JOIN FETCH a.diario d
            JOIN FETCH a.periodo p
            LEFT JOIN FETCH a.lineas l
            LEFT JOIN FETCH l.cuenta c
            LEFT JOIN FETCH l.centroCosto cc
            WHERE a.id = :id
            """)
    Optional<Asiento> buscarCompleto(@Param("id") Long id);

    @Query("""
            SELECT DISTINCT a FROM Asiento a
            JOIN FETCH a.diario d
            JOIN FETCH a.periodo p
            LEFT JOIN FETCH a.lineas l
            LEFT JOIN FETCH l.cuenta c
            LEFT JOIN FETCH l.centroCosto cc
            WHERE a.fecha BETWEEN :desde AND :hasta
            ORDER BY a.fecha ASC, a.id ASC
            """)
    List<Asiento> buscarPorRango(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    @Query("""
            SELECT DISTINCT a FROM Asiento a
            JOIN FETCH a.diario d
            JOIN FETCH a.periodo p
            LEFT JOIN FETCH a.lineas l
            LEFT JOIN FETCH l.cuenta c
            LEFT JOIN FETCH l.centroCosto cc
            WHERE a.fecha <= :hasta
            ORDER BY a.fecha ASC, a.id ASC
            """)
    List<Asiento> buscarHasta(@Param("hasta") LocalDate hasta);

    @Query("SELECT a FROM Asiento a JOIN FETCH a.diario d JOIN FETCH a.periodo p ORDER BY a.fecha DESC, a.id DESC")
    List<Asiento> listarRecientes();
}
