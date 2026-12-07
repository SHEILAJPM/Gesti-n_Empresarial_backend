package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.ActivoFijo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ActivoFijoRepository extends JpaRepository<ActivoFijo, Long> {
    Optional<ActivoFijo> findByCodigo(String codigo);
    boolean existsByCodigo(String codigo);

    @Query("""
            SELECT a FROM ActivoFijo a
            JOIN FETCH a.tablaDepreciacion t
            LEFT JOIN FETCH a.centroCosto cc
            JOIN FETCH a.cuentaActivo ca
            JOIN FETCH a.cuentaGasto cg
            JOIN FETCH a.cuentaDepAcum cd
            ORDER BY a.codigo ASC
            """)
    List<ActivoFijo> listarConDetalle();
}
