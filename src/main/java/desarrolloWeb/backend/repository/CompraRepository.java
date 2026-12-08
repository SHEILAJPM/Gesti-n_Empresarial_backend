package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.Compra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface CompraRepository extends JpaRepository<Compra, Long> {

    /* Listado con el proveedor en la misma consulta (evita una consulta por compra) */
    @Query("SELECT c FROM Compra c JOIN FETCH c.proveedor")
    List<Compra> listarConProveedor();

    /* Compras desde una fecha, con su proveedor, para vincular ingresos al almacén */
    @Query("SELECT c FROM Compra c JOIN FETCH c.proveedor WHERE c.fecha >= :desde AND c.anulada = false ORDER BY c.fecha DESC, c.id DESC")
    List<Compra> recientesConProveedor(@Param("desde") LocalDate desde);

    @Query("SELECT c FROM Compra c WHERE c.proveedor.id = :proveedorId AND c.numeroComprobante = :numero AND c.anulada = false")
    Optional<Compra> findByProveedorIdAndNumeroComprobante(@Param("proveedorId") Long proveedorId,
                                                           @Param("numero") String numeroComprobante);

    @Query("SELECT c FROM Compra c WHERE c.anulada = true AND c.anuladaEn >= :desde AND c.anuladaEn < :hastaExclusivo")
    List<Compra> buscarAnuladasPorFecha(@Param("desde") java.time.LocalDateTime desde,
                                        @Param("hastaExclusivo") java.time.LocalDateTime hastaExclusivo);

    @Query("""
            SELECT c
            FROM Compra c
            WHERE c.proveedor.id = :proveedorId
            ORDER BY c.fecha DESC
            """)
    List<Compra> buscarPorProveedor(@Param("proveedorId") Long proveedorId);

    @Query("""
            SELECT c
            FROM Compra c
            WHERE c.fecha BETWEEN :desde AND :hasta
            ORDER BY c.fecha DESC
            """)
    List<Compra> buscarPorPeriodo(@Param("desde") LocalDate desde,
                                  @Param("hasta") LocalDate hasta);

    @Query("""
            SELECT c
            FROM Compra c
            JOIN FETCH c.proveedor
            WHERE c.fecha BETWEEN :desde AND :hasta
            ORDER BY c.fecha ASC, c.id ASC
            """)
    List<Compra> buscarConProveedorPorPeriodo(@Param("desde") LocalDate desde,
                                              @Param("hasta") LocalDate hasta);

    @Query("""
            SELECT COUNT(c)
            FROM Compra c
            WHERE c.fecha BETWEEN :desde AND :hasta
            """)
    Long contarPorPeriodo(@Param("desde") LocalDate desde,
                          @Param("hasta") LocalDate hasta);
}
