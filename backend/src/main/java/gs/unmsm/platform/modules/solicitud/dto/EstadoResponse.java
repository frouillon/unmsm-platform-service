package gs.unmsm.platform.modules.solicitud.dto;

import gs.unmsm.platform.modules.solicitud.model.Estado;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Estado disponible para clasificar y consultar solicitudes.")
public record EstadoResponse(
        @Schema(description = "Identificador del estado.", example = "1")
        Long id,

        @Schema(description = "Código único del estado en UPPER_SNAKE_CASE.", example = "PENDIENTE")
        String codigo,

        @Schema(description = "Nombre visible del estado.", example = "Pendiente")
        String nombre,

        @Schema(description = "Descripción breve del estado.",
                example = "Solicitud registrada a la espera de revisión inicial.", nullable = true)
        String descripcion,

        @Schema(description = "Orden de presentación del estado.", example = "1")
        int orden,

        @Schema(description = "Indica si el estado representa el cierre final del flujo.", example = "false")
        boolean esFinal
) {

    public static EstadoResponse from(Estado estado) {
        return new EstadoResponse(
                estado.getId(),
                estado.getCodigo(),
                estado.getNombre(),
                estado.getDescripcion(),
                estado.getOrden() == null ? 0 : estado.getOrden(),
                Boolean.TRUE.equals(estado.getEsFinal()));
    }
}
