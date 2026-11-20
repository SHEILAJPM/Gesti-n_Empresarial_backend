package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.MovimientoBancario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface MovimientoBancarioRepository extends JpaRepository<MovimientoBancario, Long> {

    List<MovimientoBancario> findByFechaBetweenOrderByFechaAscIdAsc(LocalDate desde, LocalDate hasta);

    List<MovimientoBancario> findByConciliadoTipo(MovimientoBancario.Tipo tipo);

    List<MovimientoBancario> findByConciliadoTipoIsNull();

    boolean existsByFechaAndMontoAndDescripcion(LocalDate fecha, BigDecimal monto, String descripcion);
}
