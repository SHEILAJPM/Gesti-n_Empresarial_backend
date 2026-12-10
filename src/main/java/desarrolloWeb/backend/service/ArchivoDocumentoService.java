package desarrolloWeb.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class ArchivoDocumentoService {

    private final Path directorio;

    public ArchivoDocumentoService(
            @Value("${app.documentos.directorio:./documentos}")
            String rutaDirectorio) {

        this.directorio = Paths.get(rutaDirectorio)
                .toAbsolutePath()
                .normalize();
    }

    public Path obtener(String nombreArchivo) throws IOException {
        Path archivo = directorio.resolve(nombreArchivo)
                .normalize();

        if (!archivo.startsWith(directorio)) {
            throw new IOException("Ruta de archivo no válida");
        }

        return archivo;
    }

    public Path guardar(
            org.springframework.web.multipart.MultipartFile archivo,
            String nombreArchivo) throws IOException {

        Files.createDirectories(directorio);

        Path destino = obtener(nombreArchivo);

        archivo.transferTo(destino);

        return destino;
    }
}