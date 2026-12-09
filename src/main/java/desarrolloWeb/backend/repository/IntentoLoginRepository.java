package desarrolloWeb.backend.repository;

import desarrolloWeb.backend.entity.IntentoLogin;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntentoLoginRepository extends JpaRepository<IntentoLogin, String> {
}
