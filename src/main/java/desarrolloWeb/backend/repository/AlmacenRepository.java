package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.Almacen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AlmacenRepository extends JpaRepository<Almacen, Long> {

    Optional<Almacen> findFirstByPrincipalTrueOrderByIdAsc();

    List<Almacen> findAllByOrderByPrincipalDescNombreAsc();

    boolean existsByCodigo(String codigo);
}
