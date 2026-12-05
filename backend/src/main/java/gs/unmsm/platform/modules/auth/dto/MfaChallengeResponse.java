package gs.unmsm.platform.modules.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Indica que el inicio de sesión requiere un segundo factor enviado por correo.")
public record MfaChallengeResponse(
        @Schema(description = "Siempre true en esta respuesta.", example = "true")
        boolean mfaRequerido,

        @Schema(description = "Token temporal que identifica el desafío. Debe enviarse junto al código.")
        String desafio,

        @Schema(description = "Fecha y hora en que expira el desafío.", example = "2026-12-04T20:05:00Z")
        Instant desafioExpiraEn,

        @Schema(description = "Correo enmascarado al que se envió el código.", example = "ma***@unmsm.edu.pe")
        String correoEnmascarado
) {
}
