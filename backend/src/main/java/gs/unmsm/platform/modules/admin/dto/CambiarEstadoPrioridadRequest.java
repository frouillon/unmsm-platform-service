package gs.unmsm.platform.modules.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Solicitud para activar o desactivar una prioridad.")
public record CambiarEstadoPrioridadRequest(
        @Schema(description = "Nuevo estado de la prioridad (true para activar, false para desactivar).",
                example = "false", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Indica si la prioridad debe quedar activa o inactiva.")
        Boolean activo
) {
}
