package gs.unmsm.platform.modules.auth.model;

import gs.unmsm.platform.modules.usuario.model.Usuario;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Código OTP de un solo uso enviado por correo para el segundo factor.
 * Solo se guarda su hash; nunca el código en claro.
 */
@Entity
@Table(name = "codigo_mfa", indexes = {
        @Index(name = "idx_codigo_mfa_usuario", columnList = "usuario_id"),
        @Index(name = "idx_codigo_mfa_expira", columnList = "expira_en")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CodigoMfa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "codigo_hash", nullable = false, length = 255)
    private String codigoHash;

    @Column(name = "expira_en", nullable = false)
    private LocalDateTime expiraEn;

    @Column(name = "intentos", nullable = false)
    @Builder.Default
    private Integer intentos = 0;

    @Column(name = "usado", nullable = false)
    @Builder.Default
    private Boolean usado = false;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;
}
