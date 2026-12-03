package gs.unmsm.platform.modules.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos para crear o actualizar una categoría de servicio.")
public record GuardarCategoriaRequest(
        @Schema(description = "Nombre único de la categoría.", example = "Conectividad y redes",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 100)
        @NotBlank(message = "Escribe el nombre de la categoría.")
        @Size(max = 100, message = "El nombre de la categoría admite hasta 100 caracteres.")
        String nombre,

        @Schema(description = "Descripción opcional de la categoría.",
                example = "Problemas de acceso a Wi-Fi, cableado de red y puntos de acceso.",
                maxLength = 255, nullable = true)
        @Size(max = 255, message = "La descripción admite hasta 255 caracteres.")
        String descripcion,

        @Schema(description = "Identificador del área responsable activa a la que pertenece la categoría.",
                example = "3", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Selecciona un área responsable.")
        Long areaId,

        @Schema(description = "Indica si la categoría exige ubicación (pabellón, nivel y ambiente). En creación toma false por defecto; en actualización, si es null se conserva el valor actual.",
                example = "true", nullable = true)
        Boolean requiereUbicacion,

        @Schema(description = "Estado activo de la categoría. En creación toma true por defecto; en actualización, si es null se conserva el estado actual.",
                example = "true", nullable = true)
        Boolean activo
) {

    public GuardarCategoriaRequest {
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
