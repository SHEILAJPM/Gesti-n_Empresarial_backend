package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.service.RecuperacionClaveService;
import desarrolloWeb.backend.service.RecuperacionClaveService.Pendiente;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class RecuperacionClaveController {

    public record OlvideClaveRequest(@NotBlank(message = "Escribe tu usuario")
                                     @Size(max = 50, message = "Usuario demasiado largo") String usuario) {
    }

    private final RecuperacionClaveService recuperacionClaveService;

    public RecuperacionClaveController(RecuperacionClaveService recuperacionClaveService) {
        this.recuperacionClaveService = recuperacionClaveService;
    }

    /* Público: cualquiera puede pedirlo desde el login */
    @PostMapping("/api/auth/olvide-clave")
    public ResponseEntity<Map<String, String>> olvideClave(@Valid @RequestBody OlvideClaveRequest datos) {
        recuperacionClaveService.solicitar(datos.usuario());
        return ResponseEntity.accepted().body(Map.of("mensaje",
                "Si la cuenta existe, el administrador recibió tu pedido y te dará una contraseña nueva."));
    }

    /* Solo el administrador (regla general de /api/**) */
    @GetMapping("/api/usuarios/solicitudes-clave")
    public ResponseEntity<List<Pendiente>> pendientes() {
        return ResponseEntity.ok(recuperacionClaveService.pendientes());
    }
}
