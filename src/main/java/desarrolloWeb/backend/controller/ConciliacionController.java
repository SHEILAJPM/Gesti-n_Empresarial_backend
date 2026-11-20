package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.ConciliacionDtos.Candidato;
import desarrolloWeb.backend.dto.ConciliacionDtos.ConciliarRequest;
import desarrolloWeb.backend.dto.ConciliacionDtos.ImportarRequest;
import desarrolloWeb.backend.dto.ConciliacionDtos.MovimientoResponse;
import desarrolloWeb.backend.dto.ConciliacionDtos.ResultadoImportacion;
import desarrolloWeb.backend.dto.ConciliacionDtos.Resumen;
import desarrolloWeb.backend.service.ConciliacionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/* Conciliación bancaria (Contabilidad y el administrador) */
@RestController
@RequestMapping("/api/conciliacion")
public class ConciliacionController {

    private final ConciliacionService conciliacionService;

    public ConciliacionController(ConciliacionService conciliacionService) {
        this.conciliacionService = conciliacionService;
    }

    @GetMapping
    public ResponseEntity<List<MovimientoResponse>> listar(@RequestParam LocalDate desde, @RequestParam LocalDate hasta) {
        return ResponseEntity.ok(conciliacionService.listar(desde, hasta));
    }

    @GetMapping("/resumen")
    public ResponseEntity<Resumen> resumen(@RequestParam LocalDate desde, @RequestParam LocalDate hasta) {
        return ResponseEntity.ok(conciliacionService.resumen(desde, hasta));
    }

    @PostMapping("/importar")
    public ResponseEntity<ResultadoImportacion> importar(@Valid @RequestBody ImportarRequest datos, Authentication autenticacion) {
        return ResponseEntity.ok(conciliacionService.importar(datos.lineas(), autenticacion.getName()));
    }

    @PostMapping("/automatico")
    public ResponseEntity<Integer> automatico(Authentication autenticacion) {
        return ResponseEntity.ok(conciliacionService.conciliarAutomaticamente(autenticacion.getName()));
    }

    @GetMapping("/{id}/candidatos")
    public ResponseEntity<List<Candidato>> candidatos(@PathVariable Long id) {
        return ResponseEntity.ok(conciliacionService.candidatos(id));
    }

    @PostMapping("/{id}/conciliar")
    public ResponseEntity<MovimientoResponse> conciliar(@PathVariable Long id, @Valid @RequestBody ConciliarRequest datos,
                                                        Authentication autenticacion) {
        return ResponseEntity.ok(conciliacionService.conciliar(id, datos, autenticacion.getName()));
    }

    @PostMapping("/{id}/deshacer")
    public ResponseEntity<Void> deshacer(@PathVariable Long id) {
        conciliacionService.desconciliar(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        conciliacionService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
