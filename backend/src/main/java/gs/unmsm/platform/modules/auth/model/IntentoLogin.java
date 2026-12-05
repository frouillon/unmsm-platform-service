package gs.unmsm.platform.modules.auth.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Registro de intentos de inicio de sesión para aplicar el límite por correo e IP.
 * Se guardan tanto los fallos como referencias de éxito reciente; los fallos son
 * los que cuentan para el bloqueo temporal.
 */
@Entity
@Table(name = "intento_login", indexes = {
        @Index(name = "idx_intento_login_correo_ip_fecha", columnList = "correo, ip, fecha")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntentoLogin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "correo", nullable = false, length = 150)
    private String correo;

    @Column(name = "ip", nullable = false, length = 64)
    private String ip;

    @Column(name = "exitoso", nullable = false)
    @Builder.Default
    private Boolean exitoso = false;

    @Column(name = "fecha", nullable = false)
    private LocalDateTime fecha;
}
