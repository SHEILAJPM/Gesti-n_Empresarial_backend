package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.ArchivoDocumental;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ArchivoDocumentalRepository extends JpaRepository<ArchivoDocumental, Long> {
    Optional<ArchivoDocumental> findByTipoDocumentoAndCodigoDocumento(
            ArchivoDocumental.TipoDocumento tipoDocumento, String codigoDocumento);
    List<ArchivoDocumental> findByPeriodoAnioAndPeriodoMesOrderByTipoDocumentoAscCodigoDocumentoAsc(int anio, int mes);
    List<ArchivoDocumental> findByRetenerHastaBeforeAndEstadoNot(LocalDate fecha, ArchivoDocumental.Estado estado);
    List<ArchivoDocumental> findAllByOrderByPeriodoAnioDescPeriodoMesDescIdDesc();
}
