package gs.unmsm.platform.modules.auth.dto;

/** Resultado interno del login: o se entrega el token, o se pide el segundo factor. */
public record ResultadoLogin(LoginResponse acceso, MfaChallengeResponse desafio) {

    public static ResultadoLogin conAcceso(LoginResponse acceso) {
        return new ResultadoLogin(acceso, null);
    }

    public static ResultadoLogin conDesafio(MfaChallengeResponse desafio) {
        return new ResultadoLogin(null, desafio);
    }

    public boolean requiereMfa() {
        return desafio != null;
    }
}
