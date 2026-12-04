package gs.unmsm.platform.modules.solicitud.model;

import gs.unmsm.platform.modules.usuario.model.Area;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "categoria")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Categoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false, unique = true, length = 100)
    private String nombre;

    @Column(name = "descripcion", length = 255)
    private String descripcion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "area_id", nullable = false)
    private Area area;

    @Column(name = "activo", nullable = false)
    @Builder.Default
    private Boolean activo = true;

    /** Si es true, el estudiante debe indicar pabellón, piso y ambiente. Null equivale a false. */
    @Column(name = "requiere_ubicacion")
    @Builder.Default
    private Boolean requiereUbicacion = false;

    public boolean exigeUbicacion() {
        return Boolean.TRUE.equals(requiereUbicacion);
    }
}