package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.EventoContablePendiente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EventoContablePendienteRepository extends JpaRepository<EventoContablePendiente, Long> {
    List<EventoContablePendiente> findTop50ByEstadoInOrderByCreadoEnAsc(List<EventoContablePendiente.Estado> estados);
    List<EventoContablePendiente> findAllByEstadoOrderByCreadoEnAsc(EventoContablePendiente.Estado estado);
}
