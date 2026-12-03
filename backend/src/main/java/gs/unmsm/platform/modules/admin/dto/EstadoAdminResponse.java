package gs.unmsm.platform.modules.admin.dto;

import gs.unmsm.platform.modules.solicitud.model.Estado;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Detalle administrativo de un estado de solicitud.")
public record EstadoAdminResponse(
        @Schema(description = "Identificador único del estado.", example = "1")
        Long id,

        @Schema(description = "Código único del estado en formato UPPER_SNAKE_CASE.", example = "PENDIENTE")
        String codigo,

        @Schema(description = "Nombre único del estado.", example = "Pendiente")
        String nombre,

        @Schema(description = "Descripción opcional del estado.",
                example = "Solicitud registrada a la espera de revisión inicial.", nullable = true)
        String descripcion,

        @Schema(description = "Orden de presentación del estado.", example = "1")
        int orden,

        @Schema(description = "Indica si es un estado final del ciclo de vida.", example = "false")
        boolean esFinal,

        @Schema(description = "Indica si pertenece a los 6 estados base protegidos del sistema.", example = "true")
        boolean esSistema,

        @Schema(description = "Indica si el estado se encuentra activo en el catálogo.", example = "true")
        boolean activo,

        @Schema(description = "Cantidad de solicitudes que actualmente tienen este estado.", example = "4")
        long solicitudesCount,

        @Schema(description = "Cantidad de movimientos en el historial de estados que referencian este estado.",
                example = "9")
        long historialCount
) {

    public static EstadoAdminResponse from(Estado estado, long solicitudesCount, long historialCount) {
        return new EstadoAdminResponse(
                estado.getId(),
                estado.getCodigo(),
                estado.getNombre(),
                estado.getDescripcion(),
                estado.getOrden() == null ? 0 : estado.getOrden(),
                Boolean.TRUE.equals(estado.getEsFinal()),
                Boolean.TRUE.equals(estado.getEsSistema()),
                Boolean.TRUE.equals(estado.getActivo()),
                solicitudesCount,
                historialCount);
    }
}
