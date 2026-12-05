package gs.unmsm.platform.modules.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Datos para actualizar la configuración global del sistema.")
public record ActualizarConfiguracionRequest(
        @Schema(description = "Activar alertas automáticas de SLA.", example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Indica si las alertas de SLA están habilitadas.")
        Boolean slaAlertasHabilitado,

        @Schema(description = "Umbral en horas para alertas de solicitudes por vencer (1 a 168).", example = "24", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Indica el umbral de horas para alertas SLA.")
        @Min(value = 1, message = "El umbral debe ser al menos 1 hora.")
        @Max(value = 168, message = "El umbral no puede superar las 168 horas (7 días).")
        Integer slaUmbralHoras,

        @Schema(description = "Activar consolidado diario a supervisores.", example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Indica si el consolidado diario está habilitado.")
        Boolean slaConsolidadoHabilitado,

        @Schema(description = "Activar notificaciones por correo electrónico (SMTP).", example = "true", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "Indica si las notificaciones por correo están habilitadas.")
        Boolean correoNotificacionesHabilitado
) {
}