package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.MetaDtos.AvanceVendedor;
import desarrolloWeb.backend.dto.MetaDtos.MetaRequest;
import desarrolloWeb.backend.dto.MetaDtos.ProgramarPagoRequest;
import desarrolloWeb.backend.service.MetaService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class MetaController {

    private final MetaService metaService;

    public MetaController(MetaService metaService) {
        this.metaService = metaService;
    }

    @GetMapping("/api/metas")
    public ResponseEntity<List<AvanceVendedor>> avance(@RequestParam int anio, @RequestParam int mes) {
        return ResponseEntity.ok(metaService.avance(anio, mes));
    }

    @PutMapping("/api/metas/{usuario}")
    public ResponseEntity<AvanceVendedor> guardar(@PathVariable String usuario, @RequestParam int anio, @RequestParam int mes,
                                                  @Valid @RequestBody MetaRequest datos) {
        return ResponseEntity.ok(metaService.guardar(usuario, anio, mes, datos));
    }

    @PostMapping("/api/metas/{usuario}/pago")
    public ResponseEntity<AvanceVendedor> programarPago(@PathVariable String usuario, @RequestParam int anio,
                                                        @RequestParam int mes, @Valid @RequestBody ProgramarPagoRequest datos) {
        return ResponseEntity.ok(metaService.programarPago(usuario, anio, mes, datos.fechaPago()));
    }

    /* El vendedor ve su avance de los últimos 6 meses */
    @GetMapping("/api/mi/metas")
    public ResponseEntity<List<AvanceVendedor>> mias(Authentication autenticacion) {
        return ResponseEntity.ok(metaService.mias(autenticacion.getName()));
    }
}
