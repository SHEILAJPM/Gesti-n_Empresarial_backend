package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.SireDtos.ConciliarPropuestaRequest;
import desarrolloWeb.backend.dto.SireDtos.GenerarPropuestaRequest;
import desarrolloWeb.backend.dto.SireDtos.ImportarPropuestaRequest;
import desarrolloWeb.backend.dto.SireDtos.PeriodoTributarioResponse;
import desarrolloWeb.backend.dto.SireDtos.SirePropuestaResponse;
import desarrolloWeb.backend.dto.SireDtos.ValidacionPeriodoResponse;
import desarrolloWeb.backend.entity.SirePropuesta.Registro;
import desarrolloWeb.backend.service.ExportacionSunatService.Archivo;
import desarrolloWeb.backend.service.SireService;
import desarrolloWeb.backend.util.UsuarioActual;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/* SIRE (RVIE y RCE): validaciones previas, propuesta, comparación, reemplazo ZIP y conciliación de periodos. */
@RestController
@RequestMapping("/api/tributario/sire")
public class SireController {

    private final SireService sireService;

    public SireController(SireService sireService) {
        this.sireService = sireService;
    }

    @GetMapping("/validar")
    public ResponseEntity<ValidacionPeriodoResponse> validar(@RequestParam int anio, @RequestParam int mes) {
        return ResponseEntity.ok(sireService.validarPeriodo(anio, mes));
    }

    @GetMapping("/periodos")
    public ResponseEntity<List<PeriodoTributarioResponse>> listarPeriodos() {
        return ResponseEntity.ok(sireService.listarPeriodos());
    }

    @GetMapping("/periodos/{anio}/{mes}")
    public ResponseEntity<PeriodoTributarioResponse> obtenerPeriodo(@PathVariable int anio, @PathVariable int mes) {
        return ResponseEntity.ok(sireService.obtenerPeriodo(anio, mes));
    }

    @PostMapping("/periodos/{anio}/{mes}/cerrar")
    public ResponseEntity<PeriodoTributarioResponse> cerrarPeriodo(
            @PathVariable int anio,
            @PathVariable int mes,
            @RequestBody(required = false) Map<String, String> cuerpo) {
        String obs = cuerpo != null ? cuerpo.get("observacion") : null;
        return ResponseEntity.ok(sireService.cerrarPeriodo(anio, mes, obs, UsuarioActual.nombre()));
    }

    @PostMapping("/periodos/{anio}/{mes}/reabrir")
    public ResponseEntity<PeriodoTributarioResponse> reabrirPeriodo(@PathVariable int anio, @PathVariable int mes) {
        return ResponseEntity.ok(sireService.reabrirPeriodo(anio, mes, UsuarioActual.nombre()));
    }

    @GetMapping("/propuestas")
    public ResponseEntity<List<SirePropuestaResponse>> listarPropuestas(
            @RequestParam(required = false) Integer anio,
            @RequestParam(required = false) Integer mes) {
        return ResponseEntity.ok(sireService.listarPropuestas(anio, mes));
    }

    @GetMapping("/propuestas/{id}")
    public ResponseEntity<SirePropuestaResponse> obtenerPropuesta(@PathVariable Long id) {
        return ResponseEntity.ok(sireService.obtenerPropuesta(id));
    }

    @PostMapping("/propuestas/generar")
    public ResponseEntity<SirePropuestaResponse> generarPropuesta(@Valid @RequestBody GenerarPropuestaRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(sireService.generarPropuesta(req.anio(), req.mes(), req.registro(), UsuarioActual.nombre()));
    }

    @PostMapping("/propuestas/importar")
    public ResponseEntity<SirePropuestaResponse> importarPropuesta(@Valid @RequestBody ImportarPropuestaRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(sireService.importarYComparar(req, UsuarioActual.nombre()));
    }

    @PostMapping("/propuestas/{id}/conciliar")
    public ResponseEntity<SirePropuestaResponse> conciliar(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) ConciliarPropuestaRequest req) {
        return ResponseEntity.ok(sireService.conciliar(id, req, UsuarioActual.nombre()));
    }

    @GetMapping("/reemplazo")
    public ResponseEntity<byte[]> descargarReemplazo(
            @RequestParam int anio,
            @RequestParam int mes,
            @RequestParam Registro registro) {
        Archivo a = sireService.exportarReemplazoZip(anio, mes, registro);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(a.tipo()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(a.nombre()).build().toString())
                .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION)
                .body(a.contenido());
    }
}
