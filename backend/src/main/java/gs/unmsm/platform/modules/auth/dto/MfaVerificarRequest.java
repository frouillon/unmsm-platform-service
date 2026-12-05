package gs.unmsm.platform.modules.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Schema(description = "Datos para completar el segundo factor.")
public record MfaVerificarRequest(
        @Schema(description = "Token de desafío devuelto por el login.", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Falta el desafío de verificación.")
        String desafio,

        @Schema(description = "Código de 6 dígitos enviado al correo.", example = "123456",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Ingresa el código recibido.")
        @Pattern(regexp = "\\d{6}", message = "El código debe tener 6 dígitos.")
        String codigo
) {
}
