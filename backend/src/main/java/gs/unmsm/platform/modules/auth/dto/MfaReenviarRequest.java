package gs.unmsm.platform.modules.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Solicitud para reenviar el código de verificación.")
public record MfaReenviarRequest(
        @Schema(description = "Token de desafío devuelto por el login.", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Falta el desafío de verificación.")
        String desafio
) {
}
