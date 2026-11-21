package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.entity.DocumentoAusencia;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

/* Respuesta HTTP para ver o descargar un documento adjunto */
final class Documentos {

    private Documentos() {
    }

    static ResponseEntity<byte[]> descarga(DocumentoAusencia d) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(d.getTipo()))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(d.getNombre(), StandardCharsets.UTF_8).build().toString())
                .body(d.getContenido());
    }
}
