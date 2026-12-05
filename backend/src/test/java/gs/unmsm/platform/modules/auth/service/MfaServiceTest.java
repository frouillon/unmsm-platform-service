package gs.unmsm.platform.modules.auth.service;

import gs.unmsm.platform.common.security.JwtService;
import gs.unmsm.platform.modules.auth.dto.MfaChallengeResponse;
import gs.unmsm.platform.modules.auth.model.CodigoMfa;
import gs.unmsm.platform.modules.auth.repository.CodigoMfaRepository;
import gs.unmsm.platform.modules.correo.service.CorreoService;
import gs.unmsm.platform.modules.usuario.model.Rol;
import gs.unmsm.platform.modules.usuario.model.RolNombre;
import gs.unmsm.platform.modules.usuario.model.Usuario;
import gs.unmsm.platform.modules.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Segundo factor por correo: solo roles configurados, código hasheado y un solo uso.
 * Técnica: caja blanca con dobles de repositorio, correo y JWT.
 */
@ExtendWith(MockitoExtension.class)
class MfaServiceTest {

    private static final String CORREO = "admin@unmsm.edu.pe";
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-04T20:00:00Z"), ZoneOffset.UTC);

    @Mock
    CodigoMfaRepository codigos;
    @Mock
    UsuarioRepository usuarios;
    @Mock
    CorreoService correo;
    @Mock
    JwtService jwtService;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private MfaService servicio;
    private Usuario admin;

    @BeforeEach
    void crearServicio() {
        servicio = new MfaService(codigos, usuarios, encoder, correo, jwtService, RELOJ,
                true, "ADMINISTRADOR,SUPERVISOR", 3, 5, 60);
        admin = Usuario.builder()
                .id(7L)
                .nombres("Admin UNMSM")
                .correoInstitucional(CORREO)
                .passwordHash(encoder.encode("clave"))
                .rol(Rol.builder().nombre(RolNombre.ADMINISTRADOR).build())
                .activo(true)
                .build();
    }

    @Test
    void soloExigeMfaALosRolesConfigurados() {
        assertThat(servicio.requiere(admin)).isTrue();
        assertThat(servicio.requiere(Usuario.builder()
                .id(8L)
                .rol(Rol.builder().nombre(RolNombre.ESTUDIANTE).build())
                .build())).isFalse();
    }

    @Test
    void emiteDesafioYValidaElCodigoEnviadoPorCorreo() {
        when(codigos.save(any(CodigoMfa.class))).thenAnswer(invocacion -> {
            CodigoMfa guardado = invocacion.getArgument(0);
            guardado.setId(99L);
            return guardado;
        });
        when(jwtService.emitirDesafioMfa(7L, 99L))
                .thenReturn(new JwtService.TokenEmitido("desafio-token", Instant.parse("2026-12-04T20:05:00Z")));

        MfaChallengeResponse desafio = servicio.iniciar(admin);

        assertThat(desafio.mfaRequerido()).isTrue();
        assertThat(desafio.desafio()).isEqualTo("desafio-token");
        assertThat(desafio.correoEnmascarado()).isEqualTo("ad***@unmsm.edu.pe");

        ArgumentCaptor<String> texto = ArgumentCaptor.forClass(String.class);
        verify(correo).enviar(eq(CORREO), anyString(), texto.capture(), anyString());
        String codigo = extraerCodigo(texto.getValue());

        CodigoMfa guardado = capturarGuardado();
        when(jwtService.validarDesafioMfa("desafio-token"))
                .thenReturn(Optional.of(new JwtService.DesafioMfa(7L, 99L)));
        when(codigos.findByIdAndUsadoFalse(99L)).thenReturn(Optional.of(guardado));
        when(usuarios.findById(7L)).thenReturn(Optional.of(admin));

        assertThat(servicio.verificar("desafio-token", codigo)).isSameAs(admin);
        assertThat(guardado.getUsado()).isTrue();
    }

    private CodigoMfa capturarGuardado() {
        ArgumentCaptor<CodigoMfa> captor = ArgumentCaptor.forClass(CodigoMfa.class);
        verify(codigos).save(captor.capture());
        return captor.getValue();
    }

    private static String extraerCodigo(String texto) {
        Matcher matcher = Pattern.compile("\\b(\\d{6})\\b").matcher(texto);
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    @Test
    void elCodigoVenceSegunLaConfiguracion() {
        when(codigos.save(any(CodigoMfa.class))).thenAnswer(invocacion -> {
            CodigoMfa guardado = invocacion.getArgument(0);
            guardado.setId(99L);
            return guardado;
        });
        when(jwtService.emitirDesafioMfa(7L, 99L))
                .thenReturn(new JwtService.TokenEmitido("desafio-token", Instant.parse("2026-12-04T20:05:00Z")));

        servicio.iniciar(admin);

        assertThat(capturarGuardado().getExpiraEn()).isEqualTo(LocalDateTime.of(2026, 12, 4, 20, 5));
    }
}
