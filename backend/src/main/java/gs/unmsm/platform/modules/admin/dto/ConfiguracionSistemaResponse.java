package gs.unmsm.platform.modules.admin.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Parámetros globales de SLA, alertas y correo electrónico del sistema.")
public record ConfiguracionSistemaResponse(
        @Schema(description = "Activa o desactiva las alertas automáticas de vencimiento de SLA.", example = "true")
        boolean slaAlertasHabilitado,

        @Schema(description = "Horas antes del vencimiento para considerar una solicitud en riesgo (1 a 168).", example = "24")
        int slaUmbralHoras,

        @Schema(description = "Activa o desactiva el envío del resumen consolidado diario a supervisores.", example = "true")
        boolean slaConsolidadoHabilitado,

        @Schema(description = "Activa o desactiva el envío de notificaciones por correo electrónico (SMTP).", example = "true")
        boolean correoNotificacionesHabilitado
) {
}