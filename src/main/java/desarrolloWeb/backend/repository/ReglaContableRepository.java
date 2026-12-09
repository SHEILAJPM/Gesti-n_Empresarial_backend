package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.ReglaContable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReglaContableRepository extends JpaRepository<ReglaContable, Long> {

    Optional<ReglaContable> findByCodigo(String codigo);

    @Query("""
            SELECT DISTINCT r FROM ReglaContable r
            JOIN FETCH r.diario d
            LEFT JOIN FETCH r.lineas l
            LEFT JOIN FETCH l.cuenta c
            LEFT JOIN FETCH l.centroCosto cc
            WHERE r.eventoTipo = :eventoTipo AND r.activo = true
            ORDER BY r.id ASC
            """)
    List<ReglaContable> buscarActivasPorEvento(@Param("eventoTipo") String eventoTipo);

    @Query("""
            SELECT DISTINCT r FROM ReglaContable r
            JOIN FETCH r.diario d
            LEFT JOIN FETCH r.lineas l
            LEFT JOIN FETCH l.cuenta c
            LEFT JOIN FETCH l.centroCosto cc
            ORDER BY r.eventoTipo ASC, r.codigo ASC
            """)
    List<ReglaContable> listarConDetalle();
}
