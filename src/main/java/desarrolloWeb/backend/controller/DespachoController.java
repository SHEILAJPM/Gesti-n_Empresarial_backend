package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.ReporteVentasDtos.Despacho;
import desarrolloWeb.backend.dto.ReporteVentasDtos.Escaneo;
import desarrolloWeb.backend.service.AlistamientoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/* Lista de despacho y alistamiento con escáner: lo que pidió cada cliente, sin precios ni montos */
@RestController
@RequestMapping("/api/despachos")
public class DespachoController {

    public record EscaneoRequest(@NotBlank(message = "No se leyó ningún código") @Size(max = 60) String codigo) {
    }

    public record AjusteRequest(@NotNull(message = "Indica la cantidad") BigDecimal cantidad) {
    }

    public record TerminarRequest(@Size(max = 300) String observacion) {
    }

    private final AlistamientoService alistamientoService;

    public DespachoController(AlistamientoService alistamientoService) {
        this.alistamientoService = alistamientoService;
    }

    @GetMapping
    public ResponseEntity<List<Despacho>> pendientes() {
        return ResponseEntity.ok(alistamientoService.pendientes());
    }

    @GetMapping("/{ventaId}")
    public ResponseEntity<Despacho> obtener(@PathVariable Long ventaId) {
        return ResponseEntity.ok(alistamientoService.detalle(ventaId));
    }

    @PostMapping("/{ventaId}/escaneos")
    public ResponseEntity<Escaneo> escanear(@PathVariable Long ventaId, @Valid @RequestBody EscaneoRequest datos,
                                            Authentication autenticacion) {
        return ResponseEntity.ok(alistamientoService.escanear(ventaId, datos.codigo(), autenticacion.getName()));
    }

    @PutMapping("/{ventaId}/lineas/{orden}")
    public ResponseEntity<Despacho> fijar(@PathVariable Long ventaId, @PathVariable int orden, @Valid @RequestBody AjusteRequest datos,
                                          Authentication autenticacion) {
        return ResponseEntity.ok(alistamientoService.fijar(ventaId, orden, datos.cantidad(), autenticacion.getName()));
    }

    @PostMapping("/{ventaId}/listo")
    public ResponseEntity<Despacho> terminar(@PathVariable Long ventaId, @Valid @RequestBody(required = false) TerminarRequest datos,
                                             Authentication autenticacion) {
        return ResponseEntity.ok(alistamientoService.terminar(ventaId, autenticacion.getName(), datos == null ? null : datos.observacion()));
    }

    @PostMapping("/{ventaId}/reabrir")
    public ResponseEntity<Despacho> reabrir(@PathVariable Long ventaId) {
        return ResponseEntity.ok(alistamientoService.reabrir(ventaId));
    }
}
