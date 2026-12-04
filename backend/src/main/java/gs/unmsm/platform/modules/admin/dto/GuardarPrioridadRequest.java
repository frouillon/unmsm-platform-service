package gs.unmsm.platform.modules.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos para crear o actualizar una prioridad y su plazo SLA.")
public record GuardarPrioridadRequest(
        @Schema(description = "Nombre único de la prioridad.", example = "Crítica",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 50)
        @NotBlank(message = "Escribe el nombre de la prioridad.")
        @Size(max = 50, message = "El nombre de la prioridad admite hasta 50 caracteres.")
        String nombre,

        @Schema(description = "Plazo máximo de atención en días (entre 1 y 365).", example = "2",
                requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "365")
        @NotNull(message = "Indica el plazo en días (SLA).")
        @Min(value = 1, message = "El plazo SLA debe ser al menos 1 día.")
        @Max(value = 365, message = "El plazo SLA no puede superar los 365 días.")
        Integer slaDias,

        @Schema(description = "Indica si el plazo se cuenta en días hábiles (true) o calendario (false).",
                example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Indica si el plazo usa días hábiles o días calendario.")
        Boolean diasHabiles,

        @Schema(description = "Orden/nivel de prioridad (1 = mayor urgencia). En creación, si se omite se asigna al final; en actualización, si es null se conserva el valor actual.",
                example = "1", minimum = "1", maximum = "999", nullable = true)
        @Min(value = 1, message = "El orden debe ser al menos 1.")
        @Max(value = 999, message = "El orden no puede superar 999.")
        Integer orden,

        @Schema(description = "Estado activo de la prioridad. En creación toma true por defecto; en actualización, si es null se conserva el estado actual.",
                example = "true", nullable = true)
        Boolean activo
) {

    public GuardarPrioridadRequest {
        nombre = strip(nombre);
    }

    private static String strip(String valor) {
        return valor == null ? null : valor.strip();
    }
}
