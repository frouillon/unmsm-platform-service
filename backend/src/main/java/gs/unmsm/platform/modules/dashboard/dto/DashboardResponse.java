package gs.unmsm.platform.modules.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Indicadores del alcance del usuario autenticado (RF-39/RF-40).")
public record DashboardResponse(
        @Schema(description = "Total de solicitudes en el alcance (registradas).", example = "12")
        long total,

        @Schema(description = "Pendientes de atención inicial.", example = "3")
        long pendientes,

        @Schema(description = "En proceso de atención (Asignado o En proceso).", example = "4")
        long enProceso,

        @Schema(description = "Resueltas o cerradas.", example = "5")
        long resueltas,

        @Schema(description = "Solicitudes activas con plazo vencido.", example = "2")
        long vencidas,

        @Schema(description = "Porcentaje de resolución (resueltas/total); null si no hay solicitudes.",
                example = "41.7", nullable = true)
        BigDecimal porcentajeResolucion,

        @Schema(description = "Distribución por estado.")
        List<ConteoItem> porEstado,

        @Schema(description = "Distribución por categoría.")
        List<ConteoItem> porCategoria,

        @Schema(description = "Distribución por área.")
        List<ConteoItem> porArea,

        @Schema(description = "Distribución por prioridad.")
        List<ConteoItem> porPrioridad
) {
}
