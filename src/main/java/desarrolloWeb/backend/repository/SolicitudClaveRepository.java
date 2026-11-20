package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.SolicitudClave;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SolicitudClaveRepository extends JpaRepository<SolicitudClave, Long> {

    List<SolicitudClave> findByAtendidaEnIsNullOrderBySolicitadaEnAsc();

    boolean existsByUsuarioIdAndAtendidaEnIsNull(Long usuarioId);

    List<SolicitudClave> findByUsuarioIdAndAtendidaEnIsNull(Long usuarioId);
}
