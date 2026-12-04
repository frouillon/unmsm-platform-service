package gs.unmsm.platform.modules.solicitud.repository;

import gs.unmsm.platform.modules.solicitud.model.Prioridad;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PrioridadRepository extends JpaRepository<Prioridad, Long> {

    Optional<Prioridad> findByNombre(String nombre);

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    /** Prioridades activas ordenadas por nivel/orden (Urgente -> Baja), con desempate determinista. */
    @Query("""
            select p from Prioridad p
            where p.activo = true
            order by case when p.orden is null then 1 else 0 end, p.orden asc, p.slaDias asc, p.id asc
            """)
    List<Prioridad> listarActivasOrdenadas();

    /** Todas las prioridades (activas e inactivas) para administración, ordenadas por nivel/orden. */
    @Query("""
            select p from Prioridad p
            order by case when p.orden is null then 1 else 0 end, p.orden asc, p.slaDias asc, p.id asc
            """)
    List<Prioridad> listarTodasOrdenadas();

    @Query("select coalesce(max(p.orden), 0) from Prioridad p")
    int maxOrden();

    /** Bloqueo pesimista ordenado por id para impedir dejar el sistema sin prioridades activas bajo concurrencia. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Prioridad p where p.activo = true order by p.id asc")
    List<Prioridad> findActivasParaActualizar();
}
