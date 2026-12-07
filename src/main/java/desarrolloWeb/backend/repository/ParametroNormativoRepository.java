package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.ParametroNormativo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ParametroNormativoRepository extends JpaRepository<ParametroNormativo, Long> {

    @Query("""
            SELECT p FROM ParametroNormativo p
            WHERE p.codigo = :codigo
              AND p.activo = true
              AND p.vigenteDesde <= :fecha
              AND (p.vigenteHasta IS NULL OR p.vigenteHasta >= :fecha)
            ORDER BY p.vigenteDesde DESC
            """)
    List<ParametroNormativo> buscarVigentes(@Param("codigo") String codigo, @Param("fecha") LocalDate fecha);

    Optional<ParametroNormativo> findByCodigoAndVigenteDesde(String codigo, LocalDate vigenteDesde);

    List<ParametroNormativo> findAllByCodigoOrderByVigenteDesdeAsc(String codigo);

    List<ParametroNormativo> findAllByOrderByCategoriaAscCodigoAscVigenteDesdeDesc();
}
