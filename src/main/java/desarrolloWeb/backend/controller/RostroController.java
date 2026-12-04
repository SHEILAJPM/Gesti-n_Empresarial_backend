package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.RostroDtos.MarcacionPorVerificar;
import desarrolloWeb.backend.dto.RostroDtos.MiRostro;
import desarrolloWeb.backend.dto.RostroDtos.RegistrarRostroRequest;
import desarrolloWeb.backend.dto.RostroDtos.ResolverRequest;
import desarrolloWeb.backend.dto.RostroDtos.RostroPendiente;
import desarrolloWeb.backend.service.RostroService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/* Verificación facial: el trabajador registra su rostro; RRHH aprueba rostros y revisa marcaciones dudosas */
@RestController
public class RostroController {

    private final RostroService rostroService;
    private final desarrolloWeb.backend.service.AsistenciaService asistenciaService;

    public RostroController(RostroService rostroService, desarrolloWeb.backend.service.AsistenciaService asistenciaService) {
        this.rostroService = rostroService;
        this.asistenciaService = asistenciaService;
    }

    @PostMapping("/api/mi/rostro")
    public ResponseEntity<MiRostro> registrar(@Valid @RequestBody RegistrarRostroRequest datos, Authentication autenticacion) {
        return ResponseEntity.ok(rostroService.registrarMio(autenticacion.getName(), datos));
    }

    /* 204 si todavía no registró su rostro */
    @GetMapping("/api/mi/rostro")
    public ResponseEntity<MiRostro> mio(Authentication autenticacion) {
        return rostroService.mio(autenticacion.getName()).map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    @GetMapping("/api/rostros")
    public ResponseEntity<List<RostroPendiente>> rostros() {
        return ResponseEntity.ok(rostroService.rostros());
    }

    @GetMapping("/api/rostros/{trabajadorId}/foto")
    public ResponseEntity<byte[]> foto(@PathVariable Long trabajadorId) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.noStore())
                .body(rostroService.foto(trabajadorId));
    }

    @PatchMapping("/api/rostros/{trabajadorId}/resolver")
    public ResponseEntity<Void> resolverRostro(@PathVariable Long trabajadorId, @Valid @RequestBody ResolverRequest datos,
                                               Authentication autenticacion) {
        rostroService.resolverRostro(trabajadorId, datos.aprobar(), datos.motivo(), autenticacion.getName());
        return ResponseEntity.noContent().build();
    }

    /* Posible abandono de trabajo (D.S. 003-97-TR art. 25 h) */
    @GetMapping("/api/asistencia/abandono")
    public ResponseEntity<List<desarrolloWeb.backend.service.AsistenciaService.AlertaAbandono>> abandono() {
        return ResponseEntity.ok(asistenciaService.posiblesAbandonos());
    }

    @GetMapping("/api/asistencia/por-verificar")
    public ResponseEntity<List<MarcacionPorVerificar>> porVerificar() {
        return ResponseEntity.ok(rostroService.porVerificar());
    }

    @PatchMapping("/api/asistencia/marcaciones/{id}/verificar")
    public ResponseEntity<Void> verificar(@PathVariable Long id, @Valid @RequestBody ResolverRequest datos,
                                          Authentication autenticacion) {
        rostroService.resolverMarcacion(id, datos.aprobar(), autenticacion.getName());
        return ResponseEntity.noContent().build();
    }
}
