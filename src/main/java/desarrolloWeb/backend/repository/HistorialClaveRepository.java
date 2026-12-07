package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.HistorialClave;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HistorialClaveRepository extends JpaRepository<HistorialClave, Long> {
    List<HistorialClave> findTop5ByUsuarioIdOrderByCreadoEnDesc(Long usuarioId);
}
