package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.EventoContableResponse;
import desarrolloWeb.backend.entity.EventoContablePendiente;
import desarrolloWeb.backend.repository.EventoContablePendienteRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/contabilidad/eventos")
public class EventoContableController {
    private final EventoContablePendienteRepository repository;

    public EventoContableController(EventoContablePendienteRepository repository) { this.repository = repository; }

    @GetMapping
    public List<EventoContableResponse> listar(@RequestParam(required = false) EventoContablePendiente.Estado estado) {
        List<EventoContablePendiente> eventos = estado == null ? repository.findAll() : repository.findAllByEstadoOrderByCreadoEnAsc(estado);
        return eventos.stream().map(EventoContableResponse::de).toList();
    }
}
