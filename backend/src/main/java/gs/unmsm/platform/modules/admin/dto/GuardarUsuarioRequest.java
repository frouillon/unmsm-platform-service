package gs.unmsm.platform.modules.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

@Schema(description = "Datos para crear o actualizar un usuario.")
public record GuardarUsuarioRequest(
        @Schema(description = "Nombres y apellidos.", example = "Ana Torres", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Escribe los nombres y apellidos.")
        @Size(max = 150, message = "El nombre admite hasta 150 caracteres.")
        String nombres,

        @Schema(description = "Correo institucional terminado en @unmsm.edu.pe.", example = "ana.torres@unmsm.edu.pe", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "Escribe el correo institucional.")
        @Size(max = 150, message = "El correo admite hasta 150 caracteres.")
        @Pattern(regexp = "^[^@\\s]+@unmsm\\.edu\\.pe$", flags = Pattern.Flag.CASE_INSENSITIVE,
                message = "Usa un correo institucional @unmsm.edu.pe.")
        String correo,

        @Schema(description = "Contraseña. Obligatoria al crear (mín. 6 caracteres); opcional al editar (si se omite conserva la actual).", nullable = true)
        @Size(max = 100, message = "La contraseña admite hasta 100 caracteres.")
        String password,

        @Schema(description = "Identificador del rol.", example = "2", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Selecciona un rol.")
        Long rolId,

        @Schema(description = "Identificador del área (obligatorio para TECNICO y SUPERVISOR).", example = "3", nullable = true)
        Long areaId,

        @Schema(description = "Estado activo de la cuenta.", example = "true", nullable = true)
        Boolean activo
) {
    public GuardarUsuarioRequest {
        nombres = nombres == null ? null : nombres.strip();
        correo = correo == null ? null : correo.strip().toLowerCase(Locale.ROOT);
        password = password == null || password.isBlank() ? null : password;
    }
}