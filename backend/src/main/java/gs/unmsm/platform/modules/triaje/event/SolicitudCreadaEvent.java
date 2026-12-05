package gs.unmsm.platform.modules.triaje.event;

/** Datos necesarios para ejecutar el triaje después de registrar una solicitud. */
public record SolicitudCreadaEvent(
        Long solicitudId,
        String codigo,
        String asunto,
        String descripcion,
        String categoriaActual,
        String prioridadActual
) {
}
