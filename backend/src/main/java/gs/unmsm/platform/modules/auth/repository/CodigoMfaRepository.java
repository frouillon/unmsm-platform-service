package gs.unmsm.platform.modules.auth.repository;

import gs.unmsm.platform.modules.auth.model.CodigoMfa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface CodigoMfaRepository extends JpaRepository<CodigoMfa, Long> {

    Optional<CodigoMfa> findByIdAndUsadoFalse(Long id);

    @Modifying(clearAutomatically = true)
    @Query("update CodigoMfa c set c.usado = true where c.usuario.id = :usuarioId and c.usado = false")
    int invalidarAnteriores(@Param("usuarioId") Long usuarioId);

    void deleteByExpiraEnLessThan(LocalDateTime limite);
}
