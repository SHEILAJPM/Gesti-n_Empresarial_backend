package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.RegistroBitacora;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface BitacoraRepository extends JpaRepository<RegistroBitacora, Long> {

    @Query("SELECT b FROM RegistroBitacora b WHERE b.fecha >= :desde AND b.fecha < :hasta ORDER BY b.fecha DESC, b.id DESC")
    List<RegistroBitacora> buscar(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta,
                                  Pageable limite);

    @Query("SELECT b FROM RegistroBitacora b WHERE b.fecha >= :desde AND b.fecha < :hasta AND b.usuario = :usuario "
            + "ORDER BY b.fecha DESC, b.id DESC")
    List<RegistroBitacora> buscarPorUsuario(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta,
                                            @Param("usuario") String usuario, Pageable limite);

    @Modifying
    @Query("DELETE FROM RegistroBitacora b WHERE b.fecha < :antes")
    int borrarAnteriores(@Param("antes") LocalDateTime antes);
}
