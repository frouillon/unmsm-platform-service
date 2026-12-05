package gs.unmsm.platform.modules.admin.dto;

import gs.unmsm.platform.modules.usuario.model.Area;
import gs.unmsm.platform.modules.usuario.model.Usuario;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Detalle administrativo de un usuario del sistema.")
public record UsuarioAdminResponse(
        @Schema(description = "Identificador único del usuario.", example = "1")
        Long id,

        @Schema(description = "Nombres y apellidos del usuario.", example = "Carlos Quispe")
        String nombres,

        @Schema(description = "Correo institucional.", example = "carlos.quispe@unmsm.edu.pe")
        String correo,

        @Schema(description = "Identificador del rol asignado.", example = "2")
        Long rolId,

        @Schema(description = "Nombre del rol asignado.", example = "TECNICO")
        String rolNombre,

        @Schema(description = "Identificador del área asignada (null si no aplica).", example = "3", nullable = true)
        Long areaId,

        @Schema(description = "Nombre del área asignada (null si no aplica).", example = "Tecnologías de la información", nullable = true)
        String areaNombre,

        @Schema(description = "Indica si la cuenta está activa.", example = "true")
        boolean activo
) {
    public static UsuarioAdminResponse from(Usuario u) {
        Area area = u.getArea();
        return new UsuarioAdminResponse(
                u.getId(),
                u.getNombres(),
                u.getCorreoInstitucional(),
                u.getRol().getId(),
                u.getRol().getNombre(),
                area != null ? area.getId() : null,
                area != null ? area.getNombre() : null,
                Boolean.TRUE.equals(u.getActivo()));
    }
}