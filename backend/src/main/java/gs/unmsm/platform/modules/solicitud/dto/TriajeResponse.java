package gs.unmsm.platform.modules.solicitud.dto;

import gs.unmsm.platform.modules.triaje.model.TriajeSolicitud;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@Schema(description = "Sugerencia automática de triaje. Es informativa y no reemplaza los datos elegidos en la solicitud.")
public record TriajeResponse(
        @Schema(description = "Id de la categoría sugerida.", example = "1")
        Long categoriaSugeridaId,

        @Schema(description = "Nombre de la categoría sugerida.", example = "Soporte informático")
        String categoriaSugerida,

        @Schema(description = "Id de la prioridad sugerida.", example = "2")
        Long prioridadSugeridaId,

        @Schema(description = "Nombre de la prioridad sugerida.", example = "Alta")
        String prioridadSugerida,

        @Schema(description = "Resumen corto del problema.", example = "Equipo del laboratorio no enciende.")
        String resumen,

        @Schema(description = "Confianza de la sugerencia entre 0 y 1.", example = "0.72")
        Double confianza,

        @Schema(description = "Origen de la sugerencia: LLM o HEURISTICO.", example = "LLM")
        String origen,

        @Schema(description = "Palabras clave detectadas.")
        List<String> palabrasClave,

        @Schema(description = "Fecha en que se generó la sugerencia.", example = "2026-12-04T20:00:00")
        LocalDateTime fechaCreacion
) {
    public static TriajeResponse from(TriajeSolicitud triaje) {
        List<String> palabras = triaje.getPalabrasClave() == null || triaje.getPalabrasClave().isBlank()
                ? List.of()
                : Arrays.stream(triaje.getPalabrasClave().split(","))
                        .map(String::trim)
                        .filter(p -> !p.isEmpty())
                        .toList();
        return new TriajeResponse(
                triaje.getCategoriaSugerida() == null ? null : triaje.getCategoriaSugerida().getId(),
                triaje.getCategoriaSugerida() == null ? null : triaje.getCategoriaSugerida().getNombre(),
                triaje.getPrioridadSugerida() == null ? null : triaje.getPrioridadSugerida().getId(),
                triaje.getPrioridadSugerida() == null ? null : triaje.getPrioridadSugerida().getNombre(),
                triaje.getResumen(), triaje.getConfianza(), triaje.getOrigen(), palabras,
                triaje.getFechaCreacion());
    }
}
