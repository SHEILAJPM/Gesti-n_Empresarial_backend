package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.SolicitudArco;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SolicitudArcoRepository extends JpaRepository<SolicitudArco, Long> {
    Optional<SolicitudArco> findByCodigoSeguimiento(String codigoSeguimiento);
    List<SolicitudArco> findAllByOrderByFechaSolicitudDescIdDesc();
}
