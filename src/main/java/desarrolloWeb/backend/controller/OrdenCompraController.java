package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.OrdenCompraDtos.OrdenRequest;
import desarrolloWeb.backend.dto.OrdenCompraDtos.OrdenResponse;
import desarrolloWeb.backend.dto.OrdenCompraDtos.RecibirRequest;
import desarrolloWeb.backend.service.OrdenCompraService;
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

@RestController
@RequestMapping("/api/ordenes-compra")
public class OrdenCompraController {

    private final OrdenCompraService ordenService;

    public OrdenCompraController(OrdenCompraService ordenService) {
        this.ordenService = ordenService;
    }

    @GetMapping
    public ResponseEntity<List<OrdenResponse>> listar() {
        return ResponseEntity.ok(ordenService.listar());
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrdenResponse> obtener(@PathVariable Long id) {
        return ResponseEntity.ok(ordenService.obtener(id));
    }

    @PostMapping
    public ResponseEntity<OrdenResponse> crear(@Valid @RequestBody OrdenRequest datos, Authentication autenticacion) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ordenService.crear(datos, autenticacion.getName()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<OrdenResponse> actualizar(@PathVariable Long id, @Valid @RequestBody OrdenRequest datos) {
        return ResponseEntity.ok(ordenService.actualizar(id, datos));
    }

    @PatchMapping("/{id}/aprobar")
    public ResponseEntity<OrdenResponse> aprobar(@PathVariable Long id, Authentication autenticacion) {
        return ResponseEntity.ok(ordenService.aprobar(id, autenticacion.getName()));
    }

    @PatchMapping("/{id}/anular")
    public ResponseEntity<OrdenResponse> anular(@PathVariable Long id) {
        return ResponseEntity.ok(ordenService.anular(id));
    }

    @PostMapping("/{id}/recibir")
    public ResponseEntity<OrdenResponse> recibir(@PathVariable Long id, @Valid @RequestBody RecibirRequest datos,
                                                 Authentication autenticacion) {
        return ResponseEntity.ok(ordenService.recibir(id, datos, autenticacion.getName()));
    }
}
