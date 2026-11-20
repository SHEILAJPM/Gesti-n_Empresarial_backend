package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.TareaDtos.Asignable;
import desarrolloWeb.backend.dto.TareaDtos.TareaRequest;
import desarrolloWeb.backend.dto.TareaDtos.TareaResponse;
import desarrolloWeb.backend.service.TareaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/* Asignación de tareas: RRHH y los jefes de área (Administración, Contabilidad) y el administrador */
@RestController
@RequestMapping("/api/tareas")
public class TareaController {

    private final TareaService tareaService;

    public TareaController(TareaService tareaService) {
        this.tareaService = tareaService;
    }

    @GetMapping
    public ResponseEntity<List<TareaResponse>> listar() {
        return ResponseEntity.ok(tareaService.listar());
    }

    @GetMapping("/asignables")
    public ResponseEntity<List<Asignable>> asignables() {
        return ResponseEntity.ok(tareaService.asignables());
    }

    @PostMapping
    public ResponseEntity<TareaResponse> crear(@Valid @RequestBody TareaRequest datos, Authentication autenticacion) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tareaService.crear(datos, autenticacion.getName()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TareaResponse> actualizar(@PathVariable Long id, @Valid @RequestBody TareaRequest datos) {
        return ResponseEntity.ok(tareaService.actualizar(id, datos));
    }

    @PatchMapping("/{id}/cancelar")
    public ResponseEntity<TareaResponse> cancelar(@PathVariable Long id, Authentication autenticacion) {
        return ResponseEntity.ok(tareaService.cancelar(id, autenticacion.getName()));
    }
}
