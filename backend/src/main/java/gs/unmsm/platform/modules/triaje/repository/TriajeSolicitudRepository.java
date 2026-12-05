package gs.unmsm.platform.modules.triaje.repository;

import gs.unmsm.platform.modules.triaje.model.TriajeSolicitud;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TriajeSolicitudRepository extends JpaRepository<TriajeSolicitud, Long> {

    Optional<TriajeSolicitud> findBySolicitudId(Long solicitudId);

    boolean existsBySolicitudId(Long solicitudId);
}
