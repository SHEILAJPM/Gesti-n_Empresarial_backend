package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.LotePagoDtos.CrearLoteRequest;
import desarrolloWeb.backend.dto.LotePagoDtos.LoteResponse;
import desarrolloWeb.backend.service.LotePagoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/pagos/lotes")
public class LotePagoController {
    private final LotePagoService service;

    public LotePagoController(LotePagoService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<LoteResponse> generar(@Valid @RequestBody CrearLoteRequest request, Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.generar(request, auth.getName()));
    }

    @GetMapping
    public ResponseEntity<List<LoteResponse>> listar() { return ResponseEntity.ok(service.listar()); }

    @GetMapping("/{id}")
    public ResponseEntity<LoteResponse> obtener(@PathVariable Long id) { return ResponseEntity.ok(service.obtener(id)); }
}
