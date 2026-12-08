
package desarrolloWeb.backend.controller;

import desarrolloWeb.backend.entity.Documento;
import desarrolloWeb.backend.service.DocumentoService;
import desarrolloWeb.backend.service.ArchivoDocumentoService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ContentDisposition;

import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/documentos")
public class DocumentoController {

    private final DocumentoService documentoService;
    private final ArchivoDocumentoService archivoDocumentoService;

    public DocumentoController(
            DocumentoService documentoService,
            ArchivoDocumentoService archivoDocumentoService) {

        this.documentoService = documentoService;
        this.archivoDocumentoService = archivoDocumentoService;
    }

    // REGISTRAR DOCUMENTO CON ARCHIVO
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> registrar(
            @RequestParam String documentoIdentidad,
            @RequestParam String tipo,
            @RequestParam String fechaVencimiento,
            @RequestParam MultipartFile archivo) {

        try {
            Documento creado = documentoService.registrar(
                    documentoIdentidad,
                    tipo,
                    java.time.LocalDate.parse(fechaVencimiento),
                    archivo
            );

            return ResponseEntity.status(HttpStatus.CREATED).body(creado);

        } catch (NoSuchElementException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(e.getMessage());

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest()
                    .body(e.getMessage());

        } catch (IOException e) {
            return ResponseEntity.internalServerError()
                    .body("No se pudo guardar el archivo.");
        }
    }

    // LISTAR TODOS LOS DOCUMENTOS
    @GetMapping
    public ResponseEntity<List<Documento>> listar() {
        return ResponseEntity.ok(documentoService.listarTodos());
    }

    // LISTAR DOCUMENTOS POR TRABAJADOR
    @GetMapping("/trabajador/{trabajadorId}")
    public ResponseEntity<List<Documento>> listarPorTrabajador(
            @PathVariable Long trabajadorId) {

        return ResponseEntity.ok(
                documentoService.listarPorTrabajador(trabajadorId)
        );
    }

    // LISTAR DOCUMENTOS POR TRABAJADOR MEDIANTE JPQL
    @GetMapping("/trabajador/{trabajadorId}/jpql")
    public ResponseEntity<List<Documento>> listarPorTrabajadorJPQL(
            @PathVariable Long trabajadorId) {

        return ResponseEntity.ok(
                documentoService.listarPorTrabajadorJPQL(trabajadorId)
        );
    }

    // DOCUMENTOS PRÓXIMOS A VENCER
    @GetMapping("/proximos-a-vencer")
    public ResponseEntity<List<Documento>> listarProximosAVencer(
            @RequestParam(defaultValue = "30") int dias) {

        return ResponseEntity.ok(
                documentoService.listarProximosAVencer(dias)
        );
    }

    // DOCUMENTOS VENCIDOS
    @GetMapping("/vencidos")
    public ResponseEntity<List<Documento>> listarVencidos() {
        return ResponseEntity.ok(documentoService.listarVencidos());
    }

    // PREVISUALIZAR ARCHIVO (PDF, JPG, PNG)
    @GetMapping("/{id}/archivo")
    public ResponseEntity<Resource> previsualizar(
            @PathVariable Long id) throws IOException {

        return responderArchivo(id, false);
    }

    // DESCARGAR ARCHIVO
    @GetMapping("/{id}/descargar")
    public ResponseEntity<Resource> descargar(
            @PathVariable Long id) throws IOException {

        return responderArchivo(id, true);
    }

    // MÉTODO COMPARTIDO PARA LEER EL ARCHIVO
    private ResponseEntity<Resource> responderArchivo(
            Long id,
            boolean descarga) throws IOException {

        Documento documento = documentoService.obtener(id);

        if (documento.getRutaArchivo() == null ||
                documento.getRutaArchivo().isBlank()) {
            return ResponseEntity.notFound().build();
        }

        Path archivo = archivoDocumentoService.obtener(
                documento.getRutaArchivo()
        );

        Resource recurso = new UrlResource(archivo.toUri());

        if (!recurso.exists() || !recurso.isReadable()) {
            return ResponseEntity.notFound().build();
        }

        String nombre = documento.getNombreArchivo() != null
                ? documento.getNombreArchivo()
                : "documento";

        String tipo = documento.getTipoArchivo() != null
                ? documento.getTipoArchivo()
                : MediaType.APPLICATION_OCTET_STREAM_VALUE;

        String disposicion = descarga ? "attachment" : "inline";

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition
                                .builder(disposicion)
                                .filename(nombre, StandardCharsets.UTF_8)
                                .build()
                                .toString()
                )
                .contentType(MediaType.parseMediaType(tipo))
                .body(recurso);
    }
}
