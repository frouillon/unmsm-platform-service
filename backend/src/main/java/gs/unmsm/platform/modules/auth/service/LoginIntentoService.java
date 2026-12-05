package gs.unmsm.platform.modules.auth.service;

import gs.unmsm.platform.common.exception.TooManyRequestsException;
import gs.unmsm.platform.modules.auth.model.IntentoLogin;
import gs.unmsm.platform.modules.auth.repository.IntentoLoginRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Límite de intentos de inicio de sesión por correo + IP.
 *
 * <p>Los fallos se guardan en una transacción independiente ({@code REQUIRES_NEW}) porque
 * {@link AuthService} lanza una excepción al rechazar credenciales: sin separar la transacción
 * el registro del fallo se revertiría y el bloqueo nunca se activaría.</p>
 */
@Service
public class LoginIntentoService {

    private final IntentoLoginRepository intentos;
    private final Clock clock;
    private final boolean habilitado;
    private final int maxIntentos;
    private final long ventanaMinutos;
    private final long bloqueoMinutos;

    public LoginIntentoService(
            IntentoLoginRepository intentos,
            Clock clock,
            @Value("${app.login.intentos.habilitado:true}") boolean habilitado,
            @Value("${app.login.intentos.max:5}") int maxIntentos,
            @Value("${app.login.intentos.ventana-minutos:15}") long ventanaMinutos,
            @Value("${app.login.intentos.bloqueo-minutos:15}") long bloqueoMinutos) {
        this.intentos = intentos;
        this.clock = clock;
        this.habilitado = habilitado;
        this.maxIntentos = Math.max(1, maxIntentos);
        this.ventanaMinutos = Math.max(1, ventanaMinutos);
        this.bloqueoMinutos = Math.max(1, bloqueoMinutos);
    }

    /** Lanza 429 si el correo + IP ya acumuló demasiados fallos en la ventana. */
    @Transactional(readOnly = true)
    public void verificarPermitido(String correo, String ip) {
        if (!habilitado) {
            return;
        }
        LocalDateTime desde = ahora().minusMinutes(ventanaMinutos);
        long fallos = intentos.countByCorreoAndIpAndExitosoFalseAndFechaGreaterThanEqual(correo, ip, desde);
        if (fallos >= maxIntentos) {
            throw new TooManyRequestsException(
                    "Demasiados intentos fallidos. Espera unos minutos y vuelve a intentarlo.",
                    bloqueoMinutos * 60);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarFallo(String correo, String ip) {
        if (!habilitado) {
            return;
        }
        LocalDateTime ahora = ahora();
        intentos.save(IntentoLogin.builder()
                .correo(correo)
                .ip(ip)
                .exitoso(false)
                .fecha(ahora)
                .build());
        // Limpieza oportunista para que la tabla no crezca sin control.
        intentos.deleteByFechaLessThan(ahora.minusMinutes(ventanaMinutos + bloqueoMinutos));
    }

    /** Un inicio de sesión completo (incluido el segundo factor) limpia los fallos previos. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarExito(String correo, String ip) {
        if (!habilitado) {
            return;
        }
        intentos.deleteByCorreoAndIpAndExitosoFalse(correo, ip);
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
