package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.DerechohabienteDtos.Request;
import desarrolloWeb.backend.dto.DerechohabienteDtos.Response;
import desarrolloWeb.backend.service.DerechohabienteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/personal/{trabajadorId}/derechohabientes")
public class DerechohabienteController {
    private final DerechohabienteService service;
    public DerechohabienteController(DerechohabienteService service) { this.service = service; }

    @GetMapping
    public List<Response> listar(@PathVariable Long trabajadorId) { return service.listar(trabajadorId); }

    @PostMapping
    public ResponseEntity<Response> registrar(@PathVariable Long trabajadorId, @Valid @RequestBody Request request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.registrar(trabajadorId, request));
    }

    @PutMapping("/{id}")
    public Response actualizar(@PathVariable Long trabajadorId, @PathVariable Long id,
                               @Valid @RequestBody Request request) {
        return service.actualizar(trabajadorId, id, request);
    }

    @PatchMapping("/{id}/desactivar")
    public Response desactivar(@PathVariable Long trabajadorId, @PathVariable Long id) {
        return service.desactivar(trabajadorId, id);
    }
}
