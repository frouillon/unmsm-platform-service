package gs.unmsm.platform.modules.admin.dto;

import gs.unmsm.platform.modules.usuario.model.Rol;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Detalle administrativo de un rol del sistema.")
public record RolAdminResponse(
        @Schema(description = "Identificador único del rol.", example = "1")
        Long id,

        @Schema(description = "Nombre del rol.", example = "TECNICO")
        String nombre,

        @Schema(description = "Cantidad de usuarios asignados a este rol.", example = "5")
        long usuariosCount
) {
    public static RolAdminResponse from(Rol rol, long usuariosCount) {
        return new RolAdminResponse(rol.getId(), rol.getNombre(), usuariosCount);
    }
}