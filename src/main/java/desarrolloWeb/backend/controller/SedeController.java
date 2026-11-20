package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.SedeRequest;
import desarrolloWeb.backend.dto.SedeResponse;
import desarrolloWeb.backend.service.SedeService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/* Ubicación de la empresa para la asistencia por GPS */
@RestController
public class SedeController {

    private final SedeService sedeService;

    public SedeController(SedeService sedeService) {
        this.sedeService = sedeService;
    }

    /* 204 si todavía no se configuró */
    @GetMapping("/api/sede")
    public ResponseEntity<SedeResponse> obtener() {
        return sedeService.obtener().map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    @PutMapping("/api/sede")
    public ResponseEntity<SedeResponse> guardar(@Valid @RequestBody SedeRequest datos) {
        return ResponseEntity.ok(sedeService.guardar(datos));
    }

    // ---- Varias sedes ----

    @GetMapping("/api/sedes")
    public ResponseEntity<java.util.List<SedeResponse>> listar() {
        return ResponseEntity.ok(sedeService.listar());
    }

    @org.springframework.web.bind.annotation.PostMapping("/api/sedes")
    public ResponseEntity<SedeResponse> crear(@Valid @RequestBody SedeRequest datos) {
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED).body(sedeService.crear(datos));
    }

    @PutMapping("/api/sedes/{id}")
    public ResponseEntity<SedeResponse> actualizar(@org.springframework.web.bind.annotation.PathVariable Long id,
                                                   @Valid @RequestBody SedeRequest datos) {
        return ResponseEntity.ok(sedeService.actualizar(id, datos));
    }

    @org.springframework.web.bind.annotation.PatchMapping("/api/sedes/{id}/estado")
    public ResponseEntity<SedeResponse> cambiarEstado(@org.springframework.web.bind.annotation.PathVariable Long id,
                                                      @org.springframework.web.bind.annotation.RequestParam boolean activa) {
        return ResponseEntity.ok(sedeService.cambiarEstado(id, activa));
    }
}
