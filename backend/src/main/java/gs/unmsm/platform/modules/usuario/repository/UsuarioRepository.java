package gs.unmsm.platform.modules.usuario.repository;

import gs.unmsm.platform.modules.usuario.model.Usuario;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByCorreoInstitucional(String correoInstitucional);

    boolean existsByCorreoInstitucionalIgnoreCase(String correoInstitucional);

    boolean existsByCorreoInstitucionalIgnoreCaseAndIdNot(String correoInstitucional, Long id);

    @EntityGraph(attributePaths = {"rol", "area"})
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> findConRelacionesById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"rol", "area"})
    @Query("""
            select u from Usuario u
            where (:rolId is null or u.rol.id = :rolId)
              and (:areaId is null or u.area.id = :areaId)
              and (:activo is null or u.activo = :activo)
            order by u.nombres asc
            """)
    List<Usuario> buscarAdmin(
            @Param("rolId") Long rolId,
            @Param("areaId") Long areaId,
            @Param("activo") Boolean activo);

    @EntityGraph(attributePaths = {"rol", "area"})
    List<Usuario> findByRolNombreAndAreaIdAndActivoTrueOrderByNombresAsc(String rol, Long areaId);

    @EntityGraph(attributePaths = {"rol", "area"})
    List<Usuario> findByRolNombreAndActivoTrueOrderByNombresAsc(String rol);

    long countByAreaId(Long areaId);

    long countByRolNombreAndActivoTrue(String rolNombre);

    @Query("select u.area.id, count(u) from Usuario u where u.area is not null group by u.area.id")
    List<Object[]> contarPorArea();

    @Query("select u.rol.id, count(u) from Usuario u where u.rol is not null group by u.rol.id")
    List<Object[]> contarPorRol();
}