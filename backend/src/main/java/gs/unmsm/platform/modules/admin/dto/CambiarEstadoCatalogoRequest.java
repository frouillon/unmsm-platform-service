package gs.unmsm.platform.modules.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Solicitud para activar o desactivar un estado personalizado del catálogo.")
public record CambiarEstadoCatalogoRequest(
        @Schema(description = "Nueva disponibilidad del estado (true para activar, false para desactivar).",
                example = "false", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Indica si el estado debe quedar activo o inactivo.")
        Boolean activo
) {
}
