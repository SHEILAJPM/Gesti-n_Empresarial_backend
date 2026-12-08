
package desarrolloWeb.backend.service;

import desarrolloWeb.backend.entity.Documento;
import desarrolloWeb.backend.entity.Trabajador;
import desarrolloWeb.backend.repository.DocumentoRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class DocumentoService {

    private final PersonalService personalService;
    private final DocumentoRepository documentoRepository;
    private final ArchivoDocumentoService archivoDocumentoService;

    public DocumentoService(
            PersonalService personalService,
            DocumentoRepository documentoRepository,
            ArchivoDocumentoService archivoDocumentoService) {

        this.personalService = personalService;
        this.documentoRepository = documentoRepository;
        this.archivoDocumentoService = archivoDocumentoService;
    }

    @Transactional
    public Documento registrar(
            String documentoIdentidadTrabajador,
            String tipo,
            LocalDate fechaVencimiento,
            MultipartFile archivo) throws IOException {

        Trabajador trabajador =
                personalService.buscarPorDocumento(
                        documentoIdentidadTrabajador
                ).orElseThrow(() -> new NoSuchElementException(
                        "No existe un trabajador con documento "
                                + documentoIdentidadTrabajador));

        // Obtener la extensión original del archivo
        String extension = "";

        if (archivo.getOriginalFilename() != null &&
                archivo.getOriginalFilename().contains(".")) {

            extension = archivo.getOriginalFilename()
                    .substring(
                            archivo.getOriginalFilename().lastIndexOf(".")
                    );
        }

        // Generar un nombre único para almacenar el archivo
        String nombreGuardado = UUID.randomUUID() + extension;

        // Guardar el archivo físicamente
        archivoDocumentoService.guardar(
                archivo,
                nombreGuardado
        );

        // Registrar los datos del documento
        Documento documento = new Documento();

        documento.setTrabajadorId(trabajador.getId());
        documento.setTipo(tipo);
        documento.setFechaVencimiento(fechaVencimiento);
        documento.setNombreArchivo(archivo.getOriginalFilename());
        documento.setRutaArchivo(nombreGuardado);
        documento.setTipoArchivo(archivo.getContentType());

        return documentoRepository.save(documento);
    }

    public List<Documento> listarTodos() {
        return documentoRepository.findAll();
    }

    public List<Documento> listarPorTrabajador(Long trabajadorId) {
        return documentoRepository.findByTrabajadorId(trabajadorId);
    }

    public List<Documento> listarPorTrabajadorJPQL(Long trabajadorId) {
        return documentoRepository.buscarPorTrabajadorJPQL(trabajadorId);
    }

    public List<Documento> listarProximosAVencer(int diasUmbral) {
        LocalDate hoy = LocalDate.now();
        LocalDate limite = hoy.plusDays(Math.max(0, diasUmbral));

        return documentoRepository.findAll().stream()
                .filter(d -> d.getFechaVencimiento() != null)
                .filter(d -> !d.getFechaVencimiento().isBefore(hoy))
                .filter(d -> !d.getFechaVencimiento().isAfter(limite))
                .toList();
    }

    public List<Documento> listarVencidos() {
        LocalDate hoy = LocalDate.now();

        return documentoRepository.findAll().stream()
                .filter(d -> d.getFechaVencimiento() != null)
                .filter(d -> d.getFechaVencimiento().isBefore(hoy))
                .toList();
    }

    public Documento obtener(Long id) {
        return documentoRepository.findById(id)
                .orElseThrow(() ->
                        new NoSuchElementException(
                                "Documento no encontrado"));
    }
}
