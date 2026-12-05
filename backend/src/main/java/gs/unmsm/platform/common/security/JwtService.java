package gs.unmsm.platform.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

@Service
public class JwtService {

    private static final String CLAIM_NOMBRES = "nombres";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_AREA = "areaId";
    private static final String CLAIM_PROPOSITO = "proposito";
    private static final String CLAIM_CODIGO_MFA = "codigoMfaId";
    private static final String PROPOSITO_MFA = "MFA";

    private final SecretKey key;
    private final Duration expiration;
    private final Duration mfaExpiration;

    /** Constructor para pruebas unitarias que no necesitan configurar el tiempo del desafío MFA. */
    public JwtService(String secret, long expirationMinutes) {
        this(secret, expirationMinutes, 5);
    }

    @Autowired
    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.expiration-minutes}") long expirationMinutes,
                      @Value("${app.mfa.codigo-expira-minutos:5}") long mfaExpirationMinutes) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.expiration = Duration.ofMinutes(expirationMinutes);
        this.mfaExpiration = Duration.ofMinutes(mfaExpirationMinutes);
    }

    public TokenEmitido emitir(UsuarioAutenticado usuario) {
        Instant ahora = Instant.now();
        Instant expiraEn = ahora.plus(expiration);
        String token = Jwts.builder()
                .subject(String.valueOf(usuario.id()))
                .claim(CLAIM_NOMBRES, usuario.nombres())
                .claim(CLAIM_ROLE, usuario.rol())
                .claim(CLAIM_AREA, usuario.areaId())
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(expiraEn))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
        return new TokenEmitido(token, expiraEn);
    }

    /** Token corto que solo sirve para completar el segundo factor. */
    public TokenEmitido emitirDesafioMfa(Long usuarioId, Long codigoMfaId) {
        Instant ahora = Instant.now();
        Instant expiraEn = ahora.plus(mfaExpiration);
        String token = Jwts.builder()
                .subject(String.valueOf(usuarioId))
                .claim(CLAIM_PROPOSITO, PROPOSITO_MFA)
                .claim(CLAIM_CODIGO_MFA, codigoMfaId)
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(expiraEn))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
        return new TokenEmitido(token, expiraEn);
    }

    public Optional<DesafioMfa> validarDesafioMfa(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            if (!PROPOSITO_MFA.equals(claims.get(CLAIM_PROPOSITO, String.class))) {
                return Optional.empty();
            }
            Number codigoId = claims.get(CLAIM_CODIGO_MFA, Number.class);
            if (codigoId == null) {
                return Optional.empty();
            }
            return Optional.of(new DesafioMfa(Long.valueOf(claims.getSubject()), codigoId.longValue()));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    /**
     * Devuelve vacío si el token está mal formado, tiene firma inválida o expiró.
     * Los tokens de desafío MFA se rechazan aquí para que no sirvan como token de acceso.
     */
    public Optional<UsuarioAutenticado> validar(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            if (claims.get(CLAIM_PROPOSITO) != null) {
                return Optional.empty();
            }
            Number areaId = claims.get(CLAIM_AREA, Number.class);
            return Optional.of(new UsuarioAutenticado(
                    Long.valueOf(claims.getSubject()),
                    claims.get(CLAIM_NOMBRES, String.class),
                    claims.get(CLAIM_ROLE, String.class),
                    areaId == null ? null : areaId.longValue()));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public record TokenEmitido(String token, Instant expiraEn) {
    }

    public record DesafioMfa(Long usuarioId, Long codigoMfaId) {
    }
}
