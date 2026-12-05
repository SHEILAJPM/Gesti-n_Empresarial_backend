package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.service.BeneficioService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/* Beneficios sociales: gratificaciones (julio y diciembre), CTS (mayo y noviembre) y liquidación al cese */
@RestController
@RequestMapping("/api/beneficios")
public class BeneficioController {

    public record PagarRequest(@NotNull(message = "Indica la fecha de pago") LocalDate fechaPago) {
    }

    private final BeneficioService beneficioService;

    public BeneficioController(BeneficioService beneficioService) {
        this.beneficioService = beneficioService;
    }

    @GetMapping("/gratificacion")
    public ResponseEntity<BeneficioService.Resultado> gratificacion(@RequestParam int anio, @RequestParam int mes) {
        return ResponseEntity.ok(beneficioService.gratificacion(anio, mes));
    }

    @PostMapping("/gratificacion/pagar")
    public ResponseEntity<BeneficioService.Resultado> pagarGratificacion(@RequestParam int anio, @RequestParam int mes,
                                                                         @Valid @RequestBody PagarRequest datos,
                                                                         Authentication autenticacion) {
        return ResponseEntity.ok(beneficioService.pagarGratificacion(anio, mes, datos.fechaPago(), autenticacion.getName()));
    }

    @GetMapping("/cts")
    public ResponseEntity<BeneficioService.Resultado> cts(@RequestParam int anio, @RequestParam int mes) {
        return ResponseEntity.ok(beneficioService.cts(anio, mes));
    }

    @PostMapping("/cts/pagar")
    public ResponseEntity<BeneficioService.Resultado> pagarCts(@RequestParam int anio, @RequestParam int mes,
                                                               @Valid @RequestBody PagarRequest datos,
                                                               Authentication autenticacion) {
        return ResponseEntity.ok(beneficioService.pagarCts(anio, mes, datos.fechaPago(), autenticacion.getName()));
    }

    /* fechaCese opcional: sin ella usa la del cese registrado o simula con la fecha de hoy */
    @GetMapping("/liquidacion/{trabajadorId}")
    public ResponseEntity<BeneficioService.Liquidacion> liquidacion(@PathVariable Long trabajadorId,
                                                                    @RequestParam(required = false) LocalDate fechaCese) {
        return ResponseEntity.ok(beneficioService.liquidacion(trabajadorId, fechaCese));
    }

    @PostMapping("/liquidacion/{trabajadorId}/pagar")
    public ResponseEntity<BeneficioService.Liquidacion> pagarLiquidacion(@PathVariable Long trabajadorId,
                                                                         @Valid @RequestBody PagarRequest datos,
                                                                         Authentication autenticacion) {
        return ResponseEntity.ok(beneficioService.pagarLiquidacion(trabajadorId, datos.fechaPago(), autenticacion.getName()));
    }
}
