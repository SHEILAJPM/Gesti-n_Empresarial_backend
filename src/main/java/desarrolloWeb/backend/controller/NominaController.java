package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.NominaDtos.AcuerdoRequest;
import desarrolloWeb.backend.dto.NominaDtos.AcuerdoResponse;
import desarrolloWeb.backend.dto.NominaDtos.DescuentoRequest;
import desarrolloWeb.backend.dto.NominaDtos.DescuentoResponse;
import desarrolloWeb.backend.dto.NominaDtos.SobretiempoRequest;
import desarrolloWeb.backend.dto.NominaDtos.SobretiempoResponse;
import desarrolloWeb.backend.service.AcuerdoVacacionalService;
import desarrolloWeb.backend.service.DescuentoProgramadoService;
import desarrolloWeb.backend.service.SobretiempoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/* Gestión laboral de RRHH: sobretiempo, descuentos programados (adelantos y retenciones judiciales)
   y acuerdos de reducción de vacaciones. Todo se refleja en la planilla del mes. */
@RestController
public class NominaController {

    private final SobretiempoService sobretiempoService;
    private final DescuentoProgramadoService descuentoService;
    private final AcuerdoVacacionalService acuerdoService;

    public NominaController(SobretiempoService sobretiempoService, DescuentoProgramadoService descuentoService,
                            AcuerdoVacacionalService acuerdoService) {
        this.sobretiempoService = sobretiempoService;
        this.descuentoService = descuentoService;
        this.acuerdoService = acuerdoService;
    }

    @GetMapping("/api/sobretiempos")
    public ResponseEntity<List<SobretiempoResponse>> sobretiempos(@RequestParam int anio, @RequestParam int mes) {
        return ResponseEntity.ok(sobretiempoService.listar(anio, mes));
    }

    @PostMapping("/api/sobretiempos")
    public ResponseEntity<SobretiempoResponse> registrarSobretiempo(@Valid @RequestBody SobretiempoRequest datos,
                                                                    Authentication autenticacion) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sobretiempoService.registrar(datos, autenticacion.getName()));
    }

    @DeleteMapping("/api/sobretiempos/{id}")
    public ResponseEntity<Void> eliminarSobretiempo(@PathVariable Long id) {
        sobretiempoService.eliminar(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/descuentos-programados")
    public ResponseEntity<List<DescuentoResponse>> descuentos() {
        return ResponseEntity.ok(descuentoService.listar());
    }

    @PostMapping("/api/descuentos-programados")
    public ResponseEntity<DescuentoResponse> registrarDescuento(@Valid @RequestBody DescuentoRequest datos,
                                                                Authentication autenticacion) {
        return ResponseEntity.status(HttpStatus.CREATED).body(descuentoService.registrar(datos, autenticacion.getName()));
    }

    @PatchMapping("/api/descuentos-programados/{id}/finalizar")
    public ResponseEntity<DescuentoResponse> finalizarDescuento(@PathVariable Long id, Authentication autenticacion) {
        return ResponseEntity.ok(descuentoService.finalizar(id, autenticacion.getName()));
    }

    @GetMapping("/api/acuerdos-vacacionales")
    public ResponseEntity<List<AcuerdoResponse>> acuerdos() {
        return ResponseEntity.ok(acuerdoService.listar());
    }

    @PostMapping("/api/acuerdos-vacacionales")
    public ResponseEntity<AcuerdoResponse> registrarAcuerdo(@Valid @RequestBody AcuerdoRequest datos,
                                                            Authentication autenticacion) {
        return ResponseEntity.status(HttpStatus.CREATED).body(acuerdoService.registrar(datos, autenticacion.getName()));
    }

    @PatchMapping("/api/acuerdos-vacacionales/{id}/anular")
    public ResponseEntity<AcuerdoResponse> anularAcuerdo(@PathVariable Long id) {
        return ResponseEntity.ok(acuerdoService.anular(id));
    }
}
