package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.DepreciacionMensual;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface DepreciacionMensualRepository extends JpaRepository<DepreciacionMensual, Long> {
    boolean existsByActivoIdAndAnioAndMes(Long activoId, int anio, int mes);

    @Query("""
            SELECT d FROM DepreciacionMensual d
            JOIN FETCH d.activo a
            WHERE d.anio = :anio AND d.mes = :mes
            ORDER BY a.codigo ASC
            """)
    List<DepreciacionMensual> buscarPorPeriodo(@Param("anio") int anio, @Param("mes") int mes);
}
