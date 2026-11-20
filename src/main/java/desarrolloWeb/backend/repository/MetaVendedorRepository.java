package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.MetaVendedor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MetaVendedorRepository extends JpaRepository<MetaVendedor, Long> {

    List<MetaVendedor> findByAnioAndMes(Integer anio, Integer mes);

    Optional<MetaVendedor> findByUsuarioAndAnioAndMes(String usuario, Integer anio, Integer mes);
}
