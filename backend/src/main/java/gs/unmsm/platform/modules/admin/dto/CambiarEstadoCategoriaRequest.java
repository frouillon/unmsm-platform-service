package gs.unmsm.platform.modules.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Solicitud para activar o desactivar una categoría de servicio.")
public record CambiarEstadoCategoriaRequest(
        @Schema(description = "Nuevo estado de la categoría (true para activar, false para desactivar).",
                example = "false", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Indica si la categoría debe quedar activa o inactiva.")
        Boolean activo
) {
}
