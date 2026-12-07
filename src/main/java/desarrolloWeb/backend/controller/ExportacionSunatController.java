package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.service.ExportacionSunatService;
import desarrolloWeb.backend.service.ExportacionSunatService.Archivo;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/* Descargas para SUNAT. Los registros (PLE) son de Contabilidad (/api/tributario/**);
   el PLAME sale de la planilla (/api/planillas/**: RRHH y Contabilidad). */
@RestController
public class ExportacionSunatController {

    private final ExportacionSunatService exportacion;

    public ExportacionSunatController(ExportacionSunatService exportacion) {
        this.exportacion = exportacion;
    }

    @GetMapping("/api/tributario/ple/ventas")
    public ResponseEntity<byte[]> registroVentas(@RequestParam int anio, @RequestParam int mes) {
        return descarga(exportacion.registroVentas(anio, mes));
    }

    @GetMapping("/api/tributario/ple/compras")
    public ResponseEntity<byte[]> registroCompras(@RequestParam int anio, @RequestParam int mes) {
        return descarga(exportacion.registroCompras(anio, mes));
    }

    @GetMapping("/api/tributario/ple/kardex")
    public ResponseEntity<byte[]> registroKardex(@RequestParam int anio, @RequestParam int mes) {
        return descarga(exportacion.registroKardex(anio, mes));
    }

    @GetMapping("/api/planillas/{id}/plame")
    public ResponseEntity<byte[]> plame(@PathVariable Long id) {
        return descarga(exportacion.plame(id));
    }

    private static ResponseEntity<byte[]> descarga(Archivo a) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(a.tipo()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(a.nombre()).build().toString())
                .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION)
                .body(a.contenido());
    }
}
