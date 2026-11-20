package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.entity.RegistroBitacora;
import desarrolloWeb.backend.service.BitacoraService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/* Bitácora de cambios (solo el administrador) */
@RestController
@RequestMapping("/api/bitacora")
public class BitacoraController {

    private final BitacoraService bitacoraService;

    public BitacoraController(BitacoraService bitacoraService) {
        this.bitacoraService = bitacoraService;
    }

    @GetMapping
    public ResponseEntity<List<RegistroBitacora>> buscar(@RequestParam LocalDate desde, @RequestParam LocalDate hasta,
                                                         @RequestParam(required = false) String usuario,
                                                         @RequestParam(defaultValue = "500") int limite) {
        return ResponseEntity.ok(bitacoraService.buscar(desde, hasta, usuario, limite));
    }
}
