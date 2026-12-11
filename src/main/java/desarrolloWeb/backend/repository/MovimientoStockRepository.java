package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.MovimientoStock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface MovimientoStockRepository extends JpaRepository<MovimientoStock, Long> {

    /* Kárdex de un producto, del más reciente al más antiguo */
    List<MovimientoStock> findTop500ByProductoIdOrderByFechaDescIdDesc(Long productoId);

    /* Movimientos de un almacén, del más reciente al más antiguo. Los anteriores a los almacenes
       (sin almacén) pertenecen al principal. */
    @Query("""
            SELECT m FROM MovimientoStock m
            JOIN FETCH m.producto
            LEFT JOIN FETCH m.almacen a
            WHERE a.id = :almacenId OR (:principal = true AND a IS NULL)
            ORDER BY m.fecha DESC, m.id DESC
            """)
    List<MovimientoStock> recientesDeAlmacen(@Param("almacenId") Long almacenId, @Param("principal") boolean principal,
                                             org.springframework.data.domain.Pageable pagina);

    /* Lo que una venta sacó y lo que ya volvió (anulación o notas de crédito) */
    List<MovimientoStock> findByVentaId(Long ventaId);

    boolean existsByCompraId(Long compraId);
    List<MovimientoStock> findByCompraId(Long compraId);

    /* Fecha del último movimiento de cada producto: [productoId, fecha] */
    @Query("SELECT m.producto.id, MAX(m.fecha) FROM MovimientoStock m GROUP BY m.producto.id")
    List<Object[]> ultimoMovimientoPorProducto();

    /* Compras que ya tienen un ingreso al almacén */
    @Query("SELECT DISTINCT m.compra.id FROM MovimientoStock m WHERE m.compra.id IN :ids")
    List<Long> comprasIngresadas(@Param("ids") Collection<Long> ids);

    @Query("""
            SELECT m FROM MovimientoStock m
            JOIN FETCH m.producto
            LEFT JOIN FETCH m.almacen
            WHERE m.fecha >= :desde AND m.fecha < :hastaExclusivo
            ORDER BY m.fecha ASC, m.id ASC
            """)
    List<MovimientoStock> buscarPorPeriodo(@Param("desde") java.time.LocalDateTime desde,
                                           @Param("hastaExclusivo") java.time.LocalDateTime hastaExclusivo);
}
