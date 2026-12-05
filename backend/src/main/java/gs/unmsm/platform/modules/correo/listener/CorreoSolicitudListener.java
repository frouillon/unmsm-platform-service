package gs.unmsm.platform.modules.correo.listener;

import gs.unmsm.platform.modules.correo.event.SolicitudActualizadaEvent;
import gs.unmsm.platform.modules.correo.service.CorreoNotificacionService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class CorreoSolicitudListener {

    private final CorreoNotificacionService notificaciones;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alActualizarSolicitud(SolicitudActualizadaEvent evento) {
        notificaciones.avisarActualizacion(evento);
    }
}
