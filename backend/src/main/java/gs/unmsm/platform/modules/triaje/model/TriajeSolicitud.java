package gs.unmsm.platform.modules.triaje.model;

import gs.unmsm.platform.modules.solicitud.model.Categoria;
import gs.unmsm.platform.modules.solicitud.model.Prioridad;
import gs.unmsm.platform.modules.solicitud.model.Solicitud;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Resultado del triaje sugerido para una solicitud. Es informativo: la solicitud
 * conserva la categoría y prioridad elegidas por el estudiante.
 */
@Entity
@Table(name = "triaje_solicitud", uniqueConstraints = {
        @UniqueConstraint(name = "uk_triaje_solicitud", columnNames = "solicitud_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TriajeSolicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "solicitud_id", nullable = false, unique = true)
    private Solicitud solicitud;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_sugerida_id")
    private Categoria categoriaSugerida;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "prioridad_sugerida_id")
    private Prioridad prioridadSugerida;

    @Column(name = "resumen", columnDefinition = "TEXT")
    private String resumen;

    @Column(name = "confianza")
    private Double confianza;

    @Column(name = "origen", length = 20)
    private String origen;

    @Column(name = "palabras_clave", length = 255)
    private String palabrasClave;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;
}
