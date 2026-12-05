package gs.unmsm.platform.modules.triaje.listener;

import gs.unmsm.platform.modules.triaje.event.SolicitudCreadaEvent;
import gs.unmsm.platform.modules.triaje.service.TriajeService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Ejecuta el triaje fuera de la transacción de registro para que un fallo del LLM
 * nunca impida crear la solicitud.
 */
@Component
@RequiredArgsConstructor
public class TriajeSolicitudListener {

    private static final Logger log = LoggerFactory.getLogger(TriajeSolicitudListener.class);

    private final TriajeService triajeService;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void alCrearSolicitud(SolicitudCreadaEvent evento) {
        try {
            triajeService.analizar(evento);
        } catch (Exception e) {
            log.warn("No se pudo generar el triaje de la solicitud {}: {}", evento.codigo(), e.getMessage());
        }
    }
}
