package gs.unmsm.platform.modules.solicitud.repository;

import gs.unmsm.platform.modules.solicitud.model.Estado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface EstadoRepository extends JpaRepository<Estado, Long> {

    Optional<Estado> findByNombre(String nombre);

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    boolean existsByCodigoIgnoreCase(String codigo);

    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);

    @Query("select e from Estado e order by e.orden asc, e.id asc")
    List<Estado> listarTodosOrdenados();

    @Query("select e from Estado e where e.activo = true order by e.orden asc, e.id asc")
    List<Estado> listarActivosOrdenados();

    @Query("select coalesce(max(e.orden), 0) from Estado e")
    int maxOrden();
}
