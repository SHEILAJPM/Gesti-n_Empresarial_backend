package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.DocumentoAusencia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface DocumentoAusenciaRepository extends JpaRepository<DocumentoAusencia, Long> {

    /* Solo los ids y nombres (sin cargar los archivos) */
    @Query("SELECT d.ausenciaId, d.nombre FROM DocumentoAusencia d WHERE d.ausenciaId IN :ids")
    List<Object[]> nombres(Collection<Long> ids);
}
