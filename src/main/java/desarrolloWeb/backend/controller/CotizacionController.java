package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.CotizacionDtos.ConvertirRequest;
import desarrolloWeb.backend.dto.CotizacionDtos.CotizacionRequest;
import desarrolloWeb.backend.dto.CotizacionDtos.CotizacionResponse;
import desarrolloWeb.backend.dto.VentaResponse;
import desarrolloWeb.backend.entity.Cotizacion;
import desarrolloWeb.backend.service.CotizacionService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/cotizaciones")
public class CotizacionController {

    private final CotizacionService cotizacionService;

    public CotizacionController(CotizacionService cotizacionService) {
        this.cotizacionService = cotizacionService;
    }

    @GetMapping
    public ResponseEntity<List<CotizacionResponse>> listar() {
        return ResponseEntity.ok(cotizacionService.listar());
    }

    @GetMapping("/{id}")
    public ResponseEntity<CotizacionResponse> obtener(@PathVariable Long id) {
        return ResponseEntity.ok(cotizacionService.obtener(id));
    }

    @PostMapping
    public ResponseEntity<CotizacionResponse> crear(@Valid @RequestBody CotizacionRequest datos, Authentication autenticacion) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cotizacionService.crear(datos, autenticacion.getName()));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CotizacionResponse> actualizar(@PathVariable Long id, @Valid @RequestBody CotizacionRequest datos) {
        return ResponseEntity.ok(cotizacionService.actualizar(id, datos));
    }

    @PatchMapping("/{id}/estado")
    public ResponseEntity<CotizacionResponse> estado(@PathVariable Long id, @RequestParam Cotizacion.Estado estado) {
        return ResponseEntity.ok(cotizacionService.cambiarEstado(id, estado));
    }

    @PostMapping("/{id}/convertir")
    public ResponseEntity<VentaResponse> convertir(@PathVariable Long id, @Valid @RequestBody(required = false) ConvertirRequest datos) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cotizacionService.convertir(id, datos));
    }
}
