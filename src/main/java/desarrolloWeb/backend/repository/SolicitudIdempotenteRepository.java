package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.SolicitudIdempotente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface SolicitudIdempotenteRepository extends JpaRepository<SolicitudIdempotente, Long> {

    Optional<SolicitudIdempotente> findByUsuarioAndClave(String usuario, String clave);

    /* Borrado de las claves vencidas (retención de 48 h) */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM SolicitudIdempotente s WHERE s.expiraEn < :limite")
    int borrarExpiradas(@Param("limite") LocalDateTime limite);
}
