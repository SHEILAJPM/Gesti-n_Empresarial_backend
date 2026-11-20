package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.InventarioDtos.AlmacenRequest;
import desarrolloWeb.backend.dto.InventarioDtos.AlmacenResponse;
import desarrolloWeb.backend.service.AlmacenService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/almacenes")
public class AlmacenController {

    private final AlmacenService almacenService;

    public AlmacenController(AlmacenService almacenService) {
        this.almacenService = almacenService;
    }

    @GetMapping
    public ResponseEntity<List<AlmacenResponse>> listar() {
        return ResponseEntity.ok(almacenService.listar());
    }

    @PostMapping
    public ResponseEntity<AlmacenResponse> crear(@Valid @RequestBody AlmacenRequest datos) {
        return ResponseEntity.status(HttpStatus.CREATED).body(almacenService.crear(datos));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AlmacenResponse> actualizar(@PathVariable Long id, @Valid @RequestBody AlmacenRequest datos) {
        return ResponseEntity.ok(almacenService.actualizar(id, datos));
    }

    @PatchMapping("/{id}/estado")
    public ResponseEntity<AlmacenResponse> cambiarEstado(@PathVariable Long id, @RequestParam boolean activo) {
        return ResponseEntity.ok(almacenService.cambiarEstado(id, activo));
    }
}
