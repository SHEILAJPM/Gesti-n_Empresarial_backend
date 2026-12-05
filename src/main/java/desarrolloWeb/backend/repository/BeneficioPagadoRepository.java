package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.BeneficioPagado;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BeneficioPagadoRepository extends JpaRepository<BeneficioPagado, Long> {

    List<BeneficioPagado> findByTipoAndAnioAndMes(BeneficioPagado.Tipo tipo, int anio, int mes);

    List<BeneficioPagado> findByTrabajadorIdOrderByRegistradoEnDesc(Long trabajadorId);

    Optional<BeneficioPagado> findFirstByTipoAndTrabajadorIdOrderByAnioDescMesDesc(BeneficioPagado.Tipo tipo, Long trabajadorId);
}
