package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.Presupuesto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PresupuestoRepository extends JpaRepository<Presupuesto, Long> {
    Optional<Presupuesto> findByAnioAndMesAndCentroCostoIdAndCuentaId(int anio, int mes, Long centroCostoId, Long cuentaId);

    @Query("""
            SELECT p FROM Presupuesto p
            JOIN FETCH p.centroCosto cc
            JOIN FETCH p.cuenta c
            WHERE p.anio = :anio
            ORDER BY p.mes ASC, cc.codigo ASC, c.codigo ASC
            """)
    List<Presupuesto> buscarPorAnio(@Param("anio") int anio);
}
