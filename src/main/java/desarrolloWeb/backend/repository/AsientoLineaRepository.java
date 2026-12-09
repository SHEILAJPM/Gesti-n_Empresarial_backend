package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.AsientoLinea;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface AsientoLineaRepository extends JpaRepository<AsientoLinea, Long> {

    @Query("""
            SELECT l FROM AsientoLinea l
            JOIN FETCH l.asiento a
            JOIN FETCH l.cuenta c
            LEFT JOIN FETCH l.centroCosto cc
            WHERE a.fecha BETWEEN :desde AND :hasta
            ORDER BY c.codigo ASC, a.fecha ASC, a.id ASC, l.orden ASC
            """)
    List<AsientoLinea> buscarMovimientos(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    @Query("""
            SELECT l FROM AsientoLinea l
            JOIN FETCH l.asiento a
            JOIN FETCH l.cuenta c
            LEFT JOIN FETCH l.centroCosto cc
            WHERE a.fecha <= :hasta
            ORDER BY c.codigo ASC, a.fecha ASC, a.id ASC, l.orden ASC
            """)
    List<AsientoLinea> buscarMovimientosHasta(@Param("hasta") LocalDate hasta);
}
