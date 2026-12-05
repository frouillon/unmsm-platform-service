package gs.unmsm.platform.common.exception;

/**
 * Se lanza cuando el usuario supera el número de intentos permitidos en la ventana
 * configurada. El manejador global la traduce a HTTP 429 con la cabecera Retry-After.
 */
public class TooManyRequestsException extends RuntimeException {

    private final long retryAfterSeconds;

    public TooManyRequestsException(String message, long retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
