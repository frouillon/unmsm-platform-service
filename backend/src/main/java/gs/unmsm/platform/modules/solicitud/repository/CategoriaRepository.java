package gs.unmsm.platform.modules.solicitud.repository;

import gs.unmsm.platform.modules.solicitud.model.Categoria;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    Optional<Categoria> findByNombre(String nombre);

    @EntityGraph(attributePaths = "area")
    List<Categoria> findByActivoTrueOrderByNombreAsc();

    long countByAreaId(Long areaId);

    @Query("select c.area.id, count(c) from Categoria c where c.area is not null group by c.area.id")
    List<Object[]> contarPorArea();
}
