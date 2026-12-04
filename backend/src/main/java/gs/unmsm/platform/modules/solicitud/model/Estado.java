package gs.unmsm.platform.modules.solicitud.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "estado")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Estado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "codigo", unique = true, length = 50)
    private String codigo;

    @Column(name = "nombre", nullable = false, unique = true, length = 50)
    private String nombre;

    @Column(name = "descripcion", length = 255)
    private String descripcion;

    @Column(name = "orden", nullable = false)
    private Integer orden;

    @Column(name = "es_final")
    @Builder.Default
    private Boolean esFinal = false;

    @Column(name = "es_sistema")
    @Builder.Default
    private Boolean esSistema = false;

    @Column(name = "activo")
    @Builder.Default
    private Boolean activo = true;
}