package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.SirePropuesta;
import desarrolloWeb.backend.entity.SirePropuesta.Registro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SirePropuestaRepository extends JpaRepository<SirePropuesta, Long> {

    @Query("SELECT p FROM SirePropuesta p LEFT JOIN FETCH p.items WHERE p.id = :id")
    Optional<SirePropuesta> buscarConItems(@Param("id") Long id);

    @Query("SELECT p FROM SirePropuesta p WHERE p.anio = :anio AND p.mes = :mes AND p.registro = :registro ORDER BY p.id DESC")
    List<SirePropuesta> buscarPorPeriodoYRegistro(@Param("anio") Integer anio,
                                                   @Param("mes") Integer mes,
                                                   @Param("registro") Registro registro);

    @Query("SELECT p FROM SirePropuesta p ORDER BY p.anio DESC, p.mes DESC, p.id DESC")
    List<SirePropuesta> listarRecientes();
}
