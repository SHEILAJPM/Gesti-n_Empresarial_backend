package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.ConfiguracionContableDtos.CuentaRequest;
import desarrolloWeb.backend.dto.ConfiguracionContableDtos.CuentaResponse;
import desarrolloWeb.backend.dto.ConfiguracionContableDtos.DiarioRequest;
import desarrolloWeb.backend.dto.ConfiguracionContableDtos.DiarioResponse;
import desarrolloWeb.backend.dto.ConfiguracionContableDtos.ReglaRequest;
import desarrolloWeb.backend.dto.ConfiguracionContableDtos.ReglaResponse;
import desarrolloWeb.backend.service.ConfiguracionContableService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/contabilidad/configuracion")
public class ConfiguracionContableController {
    private final ConfiguracionContableService service;

    public ConfiguracionContableController(ConfiguracionContableService service) { this.service = service; }

    @GetMapping("/cuentas")
    public List<CuentaResponse> cuentas() { return service.listarCuentas(); }

    @PostMapping("/cuentas")
    public ResponseEntity<CuentaResponse> crearCuenta(@Valid @RequestBody CuentaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crearCuenta(request));
    }

    @PutMapping("/cuentas/{id}")
    public CuentaResponse actualizarCuenta(@PathVariable Long id, @Valid @RequestBody CuentaRequest request) {
        return service.actualizarCuenta(id, request);
    }

    @GetMapping("/diarios")
    public List<DiarioResponse> diarios() { return service.listarDiarios(); }

    @PostMapping("/diarios")
    public ResponseEntity<DiarioResponse> crearDiario(@Valid @RequestBody DiarioRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crearDiario(request));
    }

    @GetMapping("/reglas")
    public List<ReglaResponse> reglas() { return service.listarReglas(); }

    @PostMapping("/reglas")
    public ResponseEntity<ReglaResponse> crearRegla(@Valid @RequestBody ReglaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.crearRegla(request));
    }
}
