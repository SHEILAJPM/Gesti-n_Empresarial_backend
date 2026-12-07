package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.SolicitudArcoDtos;
import desarrolloWeb.backend.service.SolicitudArcoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/privacidad/arco")
public class SolicitudArcoController {
    private final SolicitudArcoService service;
    public SolicitudArcoController(SolicitudArcoService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SolicitudArcoDtos.Seguimiento crear(@Valid @RequestBody SolicitudArcoDtos.CrearRequest request) {
        return service.crear(request);
    }

    @GetMapping("/seguimiento/{codigo}")
    public SolicitudArcoDtos.Seguimiento seguimiento(@PathVariable String codigo) { return service.seguimiento(codigo); }

    @GetMapping
    public List<SolicitudArcoDtos.AdminResponse> listar() { return service.listar(); }

    @PatchMapping("/{id}")
    public SolicitudArcoDtos.AdminResponse tramitar(@PathVariable long id,
            @Valid @RequestBody SolicitudArcoDtos.TramitarRequest request, Authentication authentication) {
        return service.tramitar(id, request, authentication.getName());
    }
}
