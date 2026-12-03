package gs.unmsm.platform.modules.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos para crear o actualizar un área responsable.")
public record GuardarAreaRequest(
        @Schema(description = "Nombre único del área responsable.", example = "Bienestar universitario",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 100)
        @NotBlank(message = "Escribe el nombre del área.")
        @Size(max = 100, message = "El nombre del área admite hasta 100 caracteres.")
        String nombre,

        @Schema(description = "Descripción opcional del área.",
                example = "Atención de servicios estudiantiles, comedor y tópico.", maxLength = 255, nullable = true)
        @Size(max = 255, message = "La descripción admite hasta 255 caracteres.")
        String descripcion,

        @Schema(description = "Estado activo del área. En creación toma true por defecto; en actualización, si es null se conserva el estado actual.",
                example = "true", nullable = true)
        Boolean activo
) {

    public GuardarAreaRequest {
        nombre = strip(nombre);
        descripcion = blankToNull(descripcion);
    }

    private static String strip(String valor) {
        return valor == null ? null : valor.strip();
    }

    private static String blankToNull(String valor) {
        return valor == null || valor.isBlank() ? null : valor.strip();
    }
}
