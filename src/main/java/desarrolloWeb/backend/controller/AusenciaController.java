package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.AusenciaDtos.AusenciaRequest;
import desarrolloWeb.backend.dto.AusenciaDtos.AusenciaResponse;
import desarrolloWeb.backend.dto.AusenciaDtos.ResolverRequest;
import desarrolloWeb.backend.service.AusenciaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/* Vacaciones, descansos médicos y permisos: RRHH los revisa y registra */
@RestController
@RequestMapping("/api/ausencias")
public class AusenciaController {

    private final AusenciaService ausenciaService;

    public AusenciaController(AusenciaService ausenciaService) {
        this.ausenciaService = ausenciaService;
    }

    @GetMapping
    public ResponseEntity<List<AusenciaResponse>> listar() {
        return ResponseEntity.ok(ausenciaService.listar());
    }

    /* Se registra ya aprobada */
    @PostMapping
    public ResponseEntity<AusenciaResponse> registrar(@Valid @RequestBody AusenciaRequest datos, Authentication autenticacion) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ausenciaService.registrar(datos, autenticacion.getName()));
    }

    @PatchMapping("/{id}/resolver")
    public ResponseEntity<AusenciaResponse> resolver(@PathVariable Long id, @Valid @RequestBody ResolverRequest datos,
                                                     Authentication autenticacion) {
        return ResponseEntity.ok(ausenciaService.resolver(id, datos, autenticacion.getName()));
    }

    @PatchMapping("/{id}/anular")
    public ResponseEntity<AusenciaResponse> anular(@PathVariable Long id, Authentication autenticacion) {
        return ResponseEntity.ok(ausenciaService.anular(id, autenticacion.getName()));
    }

    /* Rol vacacional: periodos, días ganados y alertas de cada trabajador (D. Leg. 713) */
    @GetMapping("/vacaciones")
    public ResponseEntity<List<desarrolloWeb.backend.service.VacacionesService.Resumen>> rolVacacional() {
        return ResponseEntity.ok(ausenciaService.rolVacacional());
    }

    @GetMapping("/vacaciones/{trabajadorId}")
    public ResponseEntity<desarrolloWeb.backend.service.VacacionesService.Resumen> vacaciones(@PathVariable Long trabajadorId) {
        return ResponseEntity.ok(ausenciaService.vacacionesDe(trabajadorId));
    }

    /* Certificado médico o CITT adjunto */
    @GetMapping("/{id}/documento")
    public ResponseEntity<byte[]> documento(@PathVariable Long id) {
        return Documentos.descarga(ausenciaService.documento(id, null));
    }
}
