package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.AusenciaDtos.AusenciaRequest;
import desarrolloWeb.backend.dto.AusenciaDtos.AusenciaResponse;
import desarrolloWeb.backend.dto.ResumenAsistenciaResponse;
import desarrolloWeb.backend.dto.TareaDtos.EstadoRequest;
import desarrolloWeb.backend.dto.TareaDtos.TareaResponse;
import desarrolloWeb.backend.service.AsistenciaService;
import desarrolloWeb.backend.service.AusenciaService;
import desarrolloWeb.backend.service.FichaService;
import desarrolloWeb.backend.service.TareaService;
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

/* "Mi espacio" del trabajador: sus tareas, sus vacaciones y permisos y el resumen de su asistencia */
@RestController
@RequestMapping("/api/mi")
public class MiEspacioController {

    private final TareaService tareaService;
    private final AusenciaService ausenciaService;
    private final AsistenciaService asistenciaService;
    private final FichaService fichaService;

    public MiEspacioController(TareaService tareaService, AusenciaService ausenciaService,
                               AsistenciaService asistenciaService, FichaService fichaService) {
        this.tareaService = tareaService;
        this.ausenciaService = ausenciaService;
        this.asistenciaService = asistenciaService;
        this.fichaService = fichaService;
    }

    @GetMapping("/tareas")
    public ResponseEntity<List<TareaResponse>> misTareas(Authentication autenticacion) {
        return ResponseEntity.ok(tareaService.misTareas(autenticacion.getName()));
    }

    @PatchMapping("/tareas/{id}/estado")
    public ResponseEntity<TareaResponse> avanzar(@PathVariable Long id, @Valid @RequestBody EstadoRequest datos,
                                                 Authentication autenticacion) {
        return ResponseEntity.ok(tareaService.cambiarMiEstado(autenticacion.getName(), id, datos));
    }

    @GetMapping("/ausencias")
    public ResponseEntity<List<AusenciaResponse>> misAusencias(Authentication autenticacion) {
        return ResponseEntity.ok(ausenciaService.misAusencias(autenticacion.getName()));
    }

    @PostMapping("/ausencias")
    public ResponseEntity<AusenciaResponse> solicitar(@Valid @RequestBody AusenciaRequest datos, Authentication autenticacion) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ausenciaService.solicitar(autenticacion.getName(), datos));
    }

    @PatchMapping("/ausencias/{id}/retirar")
    public ResponseEntity<AusenciaResponse> retirar(@PathVariable Long id, Authentication autenticacion) {
        return ResponseEntity.ok(ausenciaService.retirarMia(autenticacion.getName(), id));
    }

    /* Mis vacaciones según ley: periodos, días ganados, plazos */
    @GetMapping("/vacaciones")
    public ResponseEntity<desarrolloWeb.backend.service.VacacionesService.Resumen> misVacaciones(Authentication autenticacion) {
        return ResponseEntity.ok(ausenciaService.misVacaciones(autenticacion.getName()));
    }

    @GetMapping("/ausencias/{id}/documento")
    public ResponseEntity<byte[]> miDocumento(@PathVariable Long id, Authentication autenticacion) {
        return Documentos.descarga(ausenciaService.documento(id, autenticacion.getName()));
    }

    @GetMapping("/asistencia/resumen")
    public ResponseEntity<ResumenAsistenciaResponse.Fila> miResumen(@RequestParam int anio, @RequestParam int mes,
                                                                    Authentication autenticacion) {
        return ResponseEntity.ok(asistenciaService.resumenDe(fichaService.de(autenticacion.getName()), anio, mes));
    }
}
