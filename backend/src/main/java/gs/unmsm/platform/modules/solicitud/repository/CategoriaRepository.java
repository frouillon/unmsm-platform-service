package gs.unmsm.platform.modules.solicitud.repository;

import gs.unmsm.platform.modules.solicitud.model.Categoria;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    Optional<Categoria> findByNombre(String nombre);

    @EntityGraph(attributePaths = "area")
    List<Categoria> findByActivoTrueAndAreaActivoTrueOrderByNombreAsc();

    @EntityGraph(attributePaths = "area")
    @Query("select c from Categoria c where c.id = :id")
    Optional<Categoria> findConAreaById(@Param("id") Long id);

    @EntityGraph(attributePaths = "area")
    @Query("""
            select c from Categoria c
            where (:areaId is null or c.area.id = :areaId)
              and (:activo is null or c.activo = :activo)
            order by c.nombre asc
            """)
    List<Categoria> buscarAdmin(@Param("areaId") Long areaId, @Param("activo") Boolean activo);

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    long countByAreaId(Long areaId);

    @Query("select c.area.id, count(c) from Categoria c where c.area is not null group by c.area.id")
    List<Object[]> contarPorArea();
}
