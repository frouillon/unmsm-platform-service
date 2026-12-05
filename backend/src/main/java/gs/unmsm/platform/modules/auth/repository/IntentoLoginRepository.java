package gs.unmsm.platform.modules.auth.repository;

import gs.unmsm.platform.modules.auth.model.IntentoLogin;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;

public interface IntentoLoginRepository extends JpaRepository<IntentoLogin, Long> {

    long countByCorreoAndIpAndExitosoFalseAndFechaGreaterThanEqual(
            String correo, String ip, LocalDateTime desde);

    void deleteByCorreoAndIpAndExitosoFalse(String correo, String ip);

    void deleteByFechaLessThan(LocalDateTime limite);
}
