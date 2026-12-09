package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.SerieComprobante;
import desarrolloWeb.backend.entity.TipoSerie;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SerieComprobanteRepository extends JpaRepository<SerieComprobante, Long> {

    Optional<SerieComprobante> findByTipo(TipoSerie tipo);

    /* Bloquea la fila hasta que la transacción que asigna el número termine: serializa la numeración */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SerieComprobante s WHERE s.tipo = :tipo")
    Optional<SerieComprobante> buscarParaActualizar(@Param("tipo") TipoSerie tipo);
}
