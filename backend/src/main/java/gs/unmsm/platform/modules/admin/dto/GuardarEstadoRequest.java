package gs.unmsm.platform.modules.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

@Schema(description = "Datos para crear o actualizar un estado en el catálogo administrativo.")
public record GuardarEstadoRequest(
        @Schema(description = "Código único en formato UPPER_SNAKE_CASE.", example = "EN_ESPERA",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 50)
        @NotBlank(message = "Escribe el código del estado.")
        @Size(max = 50, message = "El código del estado admite hasta 50 caracteres.")
        @Pattern(
                regexp = "^[A-Z0-9]+(?:_[A-Z0-9]+)*$",
                message = "El código debe usar solo letras mayúsculas, números y guiones bajos (ej. EN_ESPERA).")
        String codigo,

        @Schema(description = "Nombre único del estado.", example = "En espera de repuesto",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 50)
        @NotBlank(message = "Escribe el nombre del estado.")
        @Size(max = 50, message = "El nombre del estado admite hasta 50 caracteres.")
        String nombre,

        @Schema(description = "Descripción opcional del estado.",
                example = "La solicitud aguarda insumos externos para continuar.", maxLength = 255, nullable = true)
        @Size(max = 255, message = "La descripción admite hasta 255 caracteres.")
        String descripcion,

        @Schema(description = "Orden de presentación (1 a 999). Si se omite en creación se asigna el siguiente disponible; si se omite en actualización conserva el actual.",
                example = "7", minimum = "1", maximum = "999", nullable = true)
        @Min(value = 1, message = "El orden debe ser al menos 1.")
        @Max(value = 999, message = "El orden no puede superar 999.")
        Integer orden,

        @Schema(description = "Indica si el estado marca el cierre final del ciclo de vida. En creación toma false por defecto.",
                example = "false", nullable = true)
        Boolean esFinal,

        @Schema(description = "Disponibilidad del estado en el catálogo. En creación toma true por defecto; en actualización, si es null se conserva el valor actual.",
                example = "true", nullable = true)
        Boolean activo
) {

    public GuardarEstadoRequest {
        codigo = blankToNull(codigo);
        if (codigo != null) {
            codigo = codigo.toUpperCase(Locale.ROOT);
        }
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
