package gs.unmsm.platform.modules.correo.event;

/**
 * Datos mínimos para avisar por correo un cambio de estado o una asignación.
 * Se publica dentro de la transacción y se procesa después del commit para que un
 * fallo de SMTP no afecte la operación.
 */
public record SolicitudActualizadaEvent(
        String codigo,
        String asunto,
        String estadoDestino,
        String actorCorreo,
        String solicitanteCorreo,
        String solicitanteNombre,
        String tecnicoCorreo,
        String tecnicoNombre,
        boolean asignacion
) {
}
