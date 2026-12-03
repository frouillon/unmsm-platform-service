package gs.unmsm.platform.modules.admin.dto;

import gs.unmsm.platform.modules.solicitud.model.Categoria;
import gs.unmsm.platform.modules.usuario.model.Area;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Detalle administrativo de una categoría de servicio.")
public record CategoriaAdminResponse(
        @Schema(description = "Identificador único de la categoría.", example = "3")
        Long id,

        @Schema(description = "Nombre único de la categoría.", example = "Soporte informático")
        String nombre,

        @Schema(description = "Descripción opcional del alcance de la categoría.",
                example = "Incidencias de cómputo, red, proyectores y software institucional.", nullable = true)
        String descripcion,

        @Schema(description = "Identificador del área responsable asociada.", example = "3")
        Long areaId,

        @Schema(description = "Nombre del área responsable asociada.", example = "Tecnologías de la información")
        String areaNombre,

        @Schema(description = "Indica si el área responsable asociada está activa.", example = "true")
        boolean areaActiva,

        @Schema(description = "Indica si las solicitudes de esta categoría exigen pabellón, nivel y ambiente.",
                example = "false")
        boolean requiereUbicacion,

        @Schema(description = "Indica si la categoría está activa para nuevas solicitudes.", example = "true")
        boolean activo,

        @Schema(description = "Cantidad de solicitudes registradas bajo esta categoría.", example = "8")
        long solicitudesCount
) {

    public static CategoriaAdminResponse from(Categoria categoria, long solicitudesCount) {
        Area area = categoria.getArea();
        return new CategoriaAdminResponse(
                categoria.getId(),
                categoria.getNombre(),
                categoria.getDescripcion(),
                area != null ? area.getId() : null,
                area != null ? area.getNombre() : null,
                area != null && Boolean.TRUE.equals(area.getActivo()),
                categoria.exigeUbicacion(),
                Boolean.TRUE.equals(categoria.getActivo()),
                solicitudesCount);
    }
}
