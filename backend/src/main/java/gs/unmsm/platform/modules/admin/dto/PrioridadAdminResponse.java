package gs.unmsm.platform.modules.admin.dto;

import gs.unmsm.platform.modules.solicitud.model.Prioridad;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Detalle administrativo de una prioridad con su configuración de SLA.")
public record PrioridadAdminResponse(
        @Schema(description = "Identificador único de la prioridad.", example = "1")
        Long id,

        @Schema(description = "Nombre único de la prioridad.", example = "Urgente")
        String nombre,

        @Schema(description = "Plazo máximo de atención en días.", example = "1")
        int slaDias,

        @Schema(description = "Indica si el plazo se calcula en días hábiles (true) o calendario (false).",
                example = "false")
        boolean diasHabiles,

        @Schema(description = "Nivel de ordenamiento de la prioridad (1 = mayor urgencia).", example = "1",
                nullable = true)
        Integer orden,

        @Schema(description = "Indica si la prioridad está activa para nuevas solicitudes.", example = "true")
        boolean activo,

        @Schema(description = "Cantidad de solicitudes registradas con esta prioridad.", example = "5")
        long solicitudesCount
) {

    public static PrioridadAdminResponse from(Prioridad prioridad, long solicitudesCount) {
        return new PrioridadAdminResponse(
                prioridad.getId(),
                prioridad.getNombre(),
                prioridad.getSlaDias(),
                Boolean.TRUE.equals(prioridad.getDiasHabiles()),
                prioridad.getOrden(),
                Boolean.TRUE.equals(prioridad.getActivo()),
                solicitudesCount);
    }
}
