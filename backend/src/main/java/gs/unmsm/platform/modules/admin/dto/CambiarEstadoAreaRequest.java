package gs.unmsm.platform.modules.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Solicitud para activar o desactivar un área responsable.")
public record CambiarEstadoAreaRequest(
        @Schema(description = "Nuevo estado del área (true para activar, false para desactivar).",
                example = "false", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Indica si el área debe quedar activa o inactiva.")
        Boolean activo
) {
}
