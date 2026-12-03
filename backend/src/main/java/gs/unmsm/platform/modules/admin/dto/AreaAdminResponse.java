package gs.unmsm.platform.modules.admin.dto;

import gs.unmsm.platform.modules.usuario.model.Area;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Detalle administrativo de un área responsable.")
public record AreaAdminResponse(
        @Schema(description = "Identificador único del área.", example = "1")
        Long id,

        @Schema(description = "Nombre único del área responsable.", example = "Tecnologías de la información")
        String nombre,

        @Schema(description = "Descripción opcional de las responsabilidades del área.",
                example = "Soporte de redes, laboratorios y sistemas institucionales.", nullable = true)
        String descripcion,

        @Schema(description = "Indica si el área está activa para asignación y operación.", example = "true")
        boolean activo,

        @Schema(description = "Cantidad de categorías vinculadas al área.", example = "1")
        long categoriasCount,

        @Schema(description = "Cantidad de usuarios asignados al área.", example = "3")
        long usuariosCount,

        @Schema(description = "Cantidad de solicitudes registradas bajo el área.", example = "12")
        long solicitudesCount
) {

    public static AreaAdminResponse from(Area area, long categoriasCount, long usuariosCount, long solicitudesCount) {
        return new AreaAdminResponse(
                area.getId(),
                area.getNombre(),
                area.getDescripcion(),
                Boolean.TRUE.equals(area.getActivo()),
                categoriasCount,
                usuariosCount,
                solicitudesCount);
    }
}
