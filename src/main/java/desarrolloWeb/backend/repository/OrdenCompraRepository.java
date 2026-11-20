package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.OrdenCompra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface OrdenCompraRepository extends JpaRepository<OrdenCompra, Long> {

    @Query("SELECT o FROM OrdenCompra o JOIN FETCH o.proveedor ORDER BY o.fecha DESC, o.id DESC")
    List<OrdenCompra> listarConProveedor();

    @Query("SELECT COALESCE(MAX(o.id), 0) FROM OrdenCompra o")
    Long ultimoId();

    long countByEstado(OrdenCompra.Estado estado);
}
