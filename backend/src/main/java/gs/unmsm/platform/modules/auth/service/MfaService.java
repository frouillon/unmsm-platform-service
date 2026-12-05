package gs.unmsm.platform.modules.auth.service;

import gs.unmsm.platform.common.exception.ForbiddenException;
import gs.unmsm.platform.common.exception.TooManyRequestsException;
import gs.unmsm.platform.common.exception.UnauthorizedException;
import gs.unmsm.platform.common.security.JwtService;
import gs.unmsm.platform.modules.auth.dto.MfaChallengeResponse;
import gs.unmsm.platform.modules.auth.model.CodigoMfa;
import gs.unmsm.platform.modules.auth.repository.CodigoMfaRepository;
import gs.unmsm.platform.modules.correo.service.CorreoService;
import gs.unmsm.platform.modules.usuario.model.Usuario;
import gs.unmsm.platform.modules.usuario.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Segundo factor por correo: genera un OTP de 6 dígitos, lo guarda hasheado y lo valida.
 * Solo aplica a los roles configurados; el flag {@code app.mfa.habilitado} permite apagarlo.
 */
@Service
public class MfaService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CODIGO_INVALIDO =
            "El código no es válido o expiró. Solicita uno nuevo e inténtalo otra vez.";

    private final CodigoMfaRepository codigos;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwordEncoder;
    private final CorreoService correo;
    private final JwtService jwtService;
    private final Clock clock;
    private final boolean habilitado;
    private final List<String> rolesObligatorios;
    private final int maxIntentos;
    private final long expiraMinutos;
    private final long reenvioSegundos;

    public MfaService(
            CodigoMfaRepository codigos,
            UsuarioRepository usuarios,
            PasswordEncoder passwordEncoder,
            CorreoService correo,
            JwtService jwtService,
            Clock clock,
            @Value("${app.mfa.habilitado:false}") boolean habilitado,
            @Value("${app.mfa.roles-obligatorios:ADMINISTRADOR,SUPERVISOR}") String rolesObligatorios,
            @Value("${app.mfa.max-intentos:3}") int maxIntentos,
            @Value("${app.mfa.codigo-expira-minutos:5}") long expiraMinutos,
            @Value("${app.mfa.reenvio-segundos:60}") long reenvioSegundos) {
        this.codigos = codigos;
        this.usuarios = usuarios;
        this.passwordEncoder = passwordEncoder;
        this.correo = correo;
        this.jwtService = jwtService;
        this.clock = clock;
        this.habilitado = habilitado;
        this.rolesObligatorios = Arrays.stream(rolesObligatorios.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(String::toUpperCase)
                .toList();
        this.maxIntentos = Math.max(1, maxIntentos);
        this.expiraMinutos = Math.max(1, expiraMinutos);
        this.reenvioSegundos = Math.max(1, reenvioSegundos);
    }

    public boolean requiere(Usuario usuario) {
        return habilitado && usuario.getRol() != null
                && rolesObligatorios.contains(usuario.getRol().getNombre().toUpperCase());
    }

    @Transactional
    public MfaChallengeResponse iniciar(Usuario usuario) {
        codigos.invalidarAnteriores(usuario.getId());

        String codigo = codigoAleatorio();
        LocalDateTime ahora = ahora();
        LocalDateTime expiraEn = ahora.plusMinutes(expiraMinutos);
        CodigoMfa guardado = codigos.save(CodigoMfa.builder()
                .usuario(usuario)
                .codigoHash(passwordEncoder.encode(codigo))
                .expiraEn(expiraEn)
                .intentos(0)
                .usado(false)
                .fechaCreacion(ahora)
                .build());

        correo.enviar(usuario.getCorreoInstitucional(),
                "Tu código de verificación de San Marcos Servicios",
                "Tu código de verificación es: " + codigo + ". Vence en " + expiraMinutos + " minutos.",
                "<p>Tu código de verificación es:</p><p style=\"font-size:24px;letter-spacing:6px\"><b>"
                        + codigo + "</b></p><p>Vence en " + expiraMinutos + " minutos.</p>");

        JwtService.TokenEmitido desafio = jwtService.emitirDesafioMfa(usuario.getId(), guardado.getId());
        return new MfaChallengeResponse(true, desafio.token(), desafio.expiraEn(),
                enmascarar(usuario.getCorreoInstitucional()));
    }

    @Transactional
    public MfaChallengeResponse reenviar(String desafio) {
        JwtService.DesafioMfa datos = jwtService.validarDesafioMfa(desafio)
                .orElseThrow(() -> new UnauthorizedException("El desafío expiró. Inicia sesión nuevamente."));
        CodigoMfa actual = codigos.findById(datos.codigoMfaId())
                .filter(c -> !Boolean.TRUE.equals(c.getUsado()))
                .orElseThrow(() -> new UnauthorizedException("El desafío ya fue utilizado. Inicia sesión nuevamente."));
        LocalDateTime reenviarDesde = actual.getFechaCreacion().plusSeconds(reenvioSegundos);
        LocalDateTime ahora = ahora();
        if (ahora.isBefore(reenviarDesde)) {
            long faltan = ChronoUnit.SECONDS.between(ahora, reenviarDesde);
            throw new TooManyRequestsException("Espera antes de pedir otro código.", faltan);
        }
        Usuario usuario = usuarios.findById(datos.usuarioId())
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .orElseThrow(() -> new ForbiddenException("Tu cuenta está inactiva."));
        return iniciar(usuario);
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public Usuario verificar(String desafio, String codigo) {
        JwtService.DesafioMfa datos = jwtService.validarDesafioMfa(desafio)
                .orElseThrow(() -> new UnauthorizedException("El desafío expiró. Inicia sesión nuevamente."));

        CodigoMfa guardado = codigos.findByIdAndUsadoFalse(datos.codigoMfaId())
                .filter(c -> c.getUsuario().getId().equals(datos.usuarioId()))
                .orElseThrow(() -> new UnauthorizedException(CODIGO_INVALIDO));

        LocalDateTime ahora = ahora();
        if (guardado.getExpiraEn().isBefore(ahora)) {
            guardado.setUsado(true);
            throw new UnauthorizedException(CODIGO_INVALIDO);
        }
        if (!passwordEncoder.matches(codigo, guardado.getCodigoHash())) {
            int intentos = Optional.ofNullable(guardado.getIntentos()).orElse(0) + 1;
            guardado.setIntentos(intentos);
            if (intentos >= maxIntentos) {
                guardado.setUsado(true);
                throw new UnauthorizedException("Superaste los intentos permitidos. Inicia sesión nuevamente.");
            }
            throw new UnauthorizedException("Código incorrecto. Te quedan %d intento(s)."
                    .formatted(maxIntentos - intentos));
        }

        guardado.setUsado(true);
        return usuarios.findById(datos.usuarioId())
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .orElseThrow(() -> new ForbiddenException("Tu cuenta está inactiva."));
    }

    private String codigoAleatorio() {
        return "%06d".formatted(RANDOM.nextInt(1_000_000));
    }

    private LocalDateTime ahora() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }

    static String enmascarar(String correo) {
        int arroba = correo.indexOf('@');
        if (arroba <= 1) {
            return "***" + (arroba >= 0 ? correo.substring(arroba) : "");
        }
        return correo.substring(0, Math.min(2, arroba)) + "***" + correo.substring(arroba);
    }
}
