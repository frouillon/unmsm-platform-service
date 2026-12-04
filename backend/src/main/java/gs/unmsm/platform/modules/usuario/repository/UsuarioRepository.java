package gs.unmsm.platform.modules.usuario.repository;

import gs.unmsm.platform.modules.usuario.model.Usuario;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByCorreoInstitucional(String correoInstitucional);

    @EntityGraph(attributePaths = {"rol", "area"})
    List<Usuario> findByRolNombreAndAreaIdAndActivoTrueOrderByNombresAsc(String rol, Long areaId);

    @EntityGraph(attributePaths = {"rol", "area"})
    List<Usuario> findByRolNombreAndActivoTrueOrderByNombresAsc(String rol);

    long countByAreaId(Long areaId);

    @Query("select u.area.id, count(u) from Usuario u where u.area is not null group by u.area.id")
    List<Object[]> contarPorArea();
}
