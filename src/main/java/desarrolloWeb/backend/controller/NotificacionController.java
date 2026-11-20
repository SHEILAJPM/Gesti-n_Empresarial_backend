package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.dto.Notificacion;
import desarrolloWeb.backend.service.NotificacionService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/* Avisos de la campana: cada usuario recibe los de su rol */
@RestController
@RequestMapping("/api/notificaciones")
public class NotificacionController {

    private final NotificacionService notificacionService;

    public NotificacionController(NotificacionService notificacionService) {
        this.notificacionService = notificacionService;
    }

    @GetMapping
    public ResponseEntity<List<Notificacion>> mias(Authentication autenticacion) {
        return ResponseEntity.ok(notificacionService.de(autenticacion.getName()));
    }
}
