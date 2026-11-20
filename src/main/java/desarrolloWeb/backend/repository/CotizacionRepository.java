package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.Cotizacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface CotizacionRepository extends JpaRepository<Cotizacion, Long> {

    @Query("SELECT c FROM Cotizacion c JOIN FETCH c.cliente ORDER BY c.fecha DESC, c.id DESC")
    List<Cotizacion> listarConCliente();

    @Query("SELECT COALESCE(MAX(c.id), 0) FROM Cotizacion c")
    Long ultimoId();
}
