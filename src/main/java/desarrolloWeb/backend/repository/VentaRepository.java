package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.EstadoBaja;
import desarrolloWeb.backend.entity.EstadoSunat;
import desarrolloWeb.backend.entity.EstadoVenta;
import desarrolloWeb.backend.entity.TipoComprobante;
import desarrolloWeb.backend.entity.Venta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface VentaRepository extends JpaRepository<Venta, Long> {

    /* SUM/COUNT en la base; el promedio se divide con BigDecimal en PromedioMonetario (nunca Double) */
    interface ResumenMonto {
        BigDecimal getTotal();

        Long getCantidad();
    }

    /* Listado con el cliente en la misma consulta: sin esto se hace una consulta por venta (lento con Neon) */
    @Query("SELECT v FROM Venta v JOIN FETCH v.cliente")
    List<Venta> listarConCliente();

    /* Ventas al crédito vigentes con su cliente y cuotas (cuentas por cobrar) */
    @Query("SELECT DISTINCT v FROM Venta v JOIN FETCH v.cliente LEFT JOIN FETCH v.cuotas "
            + "WHERE v.formaPago = desarrolloWeb.backend.entity.FormaPago.CREDITO "
            + "AND v.estado = desarrolloWeb.backend.entity.EstadoVenta.EMITIDA ORDER BY v.fecha")
    List<Venta> listarAlCredito();

    /* Mayor correlativo emitido en una serie (prefijo "F001-"), calculado en la base sin traer las ventas */
    @Query(value = "SELECT MAX(CAST(SUBSTRING(numero_comprobante, :desde) AS BIGINT)) FROM ventas "
            + "WHERE numero_comprobante LIKE CONCAT(:prefijo, '%')", nativeQuery = true)
    Long maximoCorrelativo(@Param("prefijo") String prefijo, @Param("desde") int desde);

    @Query("""
            SELECT v
            FROM Venta v
            WHERE v.cliente.id = :clienteId
            ORDER BY v.fecha DESC
            """)
    List<Venta> buscarPorCliente(@Param("clienteId") Long clienteId);

    @Query("""
            SELECT v
            FROM Venta v
            WHERE v.fecha BETWEEN :desde AND :hasta
            ORDER BY v.fecha DESC
            """)
    List<Venta> buscarPorPeriodo(@Param("desde") LocalDate desde,
                                 @Param("hasta") LocalDate hasta);

    @Query("""
            SELECT v
            FROM Venta v
            JOIN FETCH v.cliente
            WHERE v.fecha BETWEEN :desde AND :hasta
            ORDER BY v.fecha ASC, v.numeroComprobante ASC
            """)
    List<Venta> buscarConClientePorPeriodo(@Param("desde") LocalDate desde,
                                           @Param("hasta") LocalDate hasta);

    @Query("""
            SELECT v
            FROM Venta v
            WHERE v.estado = :estado
              AND v.fecha BETWEEN :desde AND :hasta
            ORDER BY v.fecha DESC
            """)
    List<Venta> buscarPorEstadoYPeriodo(@Param("estado") EstadoVenta estado,
                                        @Param("desde") LocalDate desde,
                                        @Param("hasta") LocalDate hasta);

    @Query("""
            SELECT COUNT(v)
            FROM Venta v
            WHERE v.estado = :estado
              AND v.fecha BETWEEN :desde AND :hasta
            """)
    Long contarPorEstadoYPeriodo(@Param("estado") EstadoVenta estado,
                                 @Param("desde") LocalDate desde,
                                 @Param("hasta") LocalDate hasta);

    @Query("""
            SELECT COUNT(v)
            FROM Venta v
            WHERE v.tipoComprobante = :tipo
              AND v.estado = :estado
            """)
    Long contarPorTipoComprobante(@Param("tipo") TipoComprobante tipo,
                                  @Param("estado") EstadoVenta estado);

    @Query("""
            SELECT COUNT(v)
            FROM Venta v
            WHERE v.cliente.id = :clienteId
            """)
    Long contarPorCliente(@Param("clienteId") Long clienteId);

    @Query("""
            SELECT SUM(v.montoSinIgv) AS total, COUNT(v) AS cantidad
            FROM Venta v
            WHERE v.estado = :estado
              AND v.fecha BETWEEN :desde AND :hasta
            """)
    ResumenMonto resumirMontoSinIgv(@Param("estado") EstadoVenta estado,
                                    @Param("desde") LocalDate desde,
                                    @Param("hasta") LocalDate hasta);

    /* Ventas anuladas cuya baja a SUNAT quedó pendiente o falló: las recoge el reintento programado */
    @Query("""
            SELECT v.id
            FROM Venta v
            WHERE v.baja.estado IN :estados
              AND v.sunat.estado = :sunat
            ORDER BY v.id
            """)
    List<Long> idsConBajaEn(@Param("estados") Collection<EstadoBaja> estados,
                            @Param("sunat") EstadoSunat sunat);

    @Query("""
            SELECT v.id FROM Venta v
            WHERE v.baja.estado IN :estados AND v.sunat.estado = :sunat
              AND (v.baja.fechaSiguienteIntento IS NULL OR v.baja.fechaSiguienteIntento <= :ahora)
            ORDER BY v.id
            """)
    List<Long> idsConBajaVencida(@Param("estados") Collection<EstadoBaja> estados,
                                 @Param("sunat") EstadoSunat sunat,
                                 @Param("ahora") LocalDateTime ahora);

    @Query("""
            SELECT v FROM Venta v JOIN FETCH v.cliente
            WHERE v.baja.estado IN :estados AND v.sunat.estado = :sunat
            ORDER BY v.fecha DESC, v.id DESC
            """)
    List<Venta> listarBajasPendientes(@Param("estados") Collection<EstadoBaja> estados,
                                      @Param("sunat") EstadoSunat sunat);
}
