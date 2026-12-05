package gs.unmsm.platform.modules.auth.controller;

import gs.unmsm.platform.common.security.UsuarioAutenticado;
import gs.unmsm.platform.modules.auth.dto.LoginRequest;
import gs.unmsm.platform.modules.auth.dto.LoginResponse;
import gs.unmsm.platform.modules.auth.dto.MfaChallengeResponse;
import gs.unmsm.platform.modules.auth.dto.MfaReenviarRequest;
import gs.unmsm.platform.modules.auth.dto.MfaVerificarRequest;
import gs.unmsm.platform.modules.auth.dto.ResultadoLogin;
import gs.unmsm.platform.modules.auth.dto.UsuarioActualResponse;
import gs.unmsm.platform.modules.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticación", description = "Inicio de sesión, segundo factor (MFA) y datos del usuario autenticado.")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(
            summary = "Iniciar sesión",
            description = """
                    Valida las credenciales institucionales. Si el usuario pertenece a un rol que exige MFA,
                    no devuelve el token de acceso: devuelve un desafío (`mfaRequerido`, `desafio`) y envía
                    un código de 6 dígitos al correo. En caso contrario devuelve el JWT como antes.
                    El token debe enviarse en las demás peticiones como `Authorization: Bearer <token>`.
                    """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Credenciales válidas; token de acceso o desafío MFA.",
                    content = @Content(schema = @Schema(oneOf = {LoginResponse.class, MfaChallengeResponse.class}))),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "429", ref = "#/components/responses/TooManyRequests"),
            @ApiResponse(responseCode = "500", ref = "#/components/responses/InternalServerError")
    })
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        ResultadoLogin resultado = authService.login(request, clientIp(http));
        if (resultado.requiereMfa()) {
            return ResponseEntity.ok(resultado.desafio());
        }
        return ResponseEntity.ok(resultado.acceso());
    }

    @PostMapping("/mfa/verificar")
    @SecurityRequirements
    @Operation(summary = "Verificar código MFA",
            description = "Valida el código enviado por correo y devuelve el token JWT de acceso.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Código válido; devuelve el token y el usuario."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "429", ref = "#/components/responses/TooManyRequests")
    })
    public LoginResponse verificarMfa(@Valid @RequestBody MfaVerificarRequest request, HttpServletRequest http) {
        return authService.verificarMfa(request, clientIp(http));
    }

    @PostMapping("/mfa/reenviar")
    @SecurityRequirements
    @Operation(summary = "Reenviar código MFA", description = "Genera y envía un nuevo código respetando un tiempo de espera.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Nuevo desafío emitido."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "429", ref = "#/components/responses/TooManyRequests")
    })
    public MfaChallengeResponse reenviarMfa(@Valid @RequestBody MfaReenviarRequest request) {
        return authService.reenviarMfa(request);
    }

    @GetMapping("/me")
    @Operation(
            summary = "Obtener usuario autenticado",
            description = "Devuelve los datos del usuario dueño del token enviado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Datos del usuario autenticado."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized")
    })
    public UsuarioActualResponse me(@AuthenticationPrincipal UsuarioAutenticado usuario) {
        return authService.usuarioActual(usuario);
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        String real = request.getHeader("X-Real-IP");
        return real != null && !real.isBlank() ? real.trim() : request.getRemoteAddr();
    }
}
