package gs.unmsm.platform.modules.trazabilidad.repository;

import gs.unmsm.platform.modules.trazabilidad.model.HistorialEstado;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface HistorialEstadoRepository extends JpaRepository<HistorialEstado, Long> {

    @EntityGraph(attributePaths = {"estadoOrigen", "estadoDestino", "usuario"})
    List<HistorialEstado> findBySolicitudIdOrderByFechaRegistroAscIdAsc(Long solicitudId);

    interface UltimoMovimiento {
        Long getSolicitudId();

        LocalDateTime getFecha();
    }

    @Query("""
            select h.solicitud.id as solicitudId, max(h.fechaRegistro) as fecha
            from HistorialEstado h where h.solicitud.id in :ids group by h.solicitud.id
            """)
    List<UltimoMovimiento> ultimosMovimientos(@Param("ids") Collection<Long> ids);

    /** Primera vez que cada solicitud llegó a «Resuelto»: es la fecha de atención para MTTR y cumplimiento de SLA. */
    @Query("""
            select h.solicitud.id as solicitudId, min(h.fechaRegistro) as fecha
            from HistorialEstado h
            where h.solicitud.id in :ids and h.estadoDestino.nombre = 'Resuelto'
            group by h.solicitud.id
            """)
    List<UltimoMovimiento> fechasDeResolucion(@Param("ids") Collection<Long> ids);

    @Query("select count(h) from HistorialEstado h where h.estadoOrigen.id = :estadoId or h.estadoDestino.id = :estadoId")
    long contarPorEstado(@Param("estadoId") Long estadoId);

    @Query("select h.estadoDestino.id, count(h) from HistorialEstado h where h.estadoDestino is not null group by h.estadoDestino.id")
    List<Object[]> contarPorEstadoDestino();

    @Query("select h.estadoOrigen.id, count(h) from HistorialEstado h where h.estadoOrigen is not null and h.estadoOrigen.id <> h.estadoDestino.id group by h.estadoOrigen.id")
    List<Object[]> contarPorEstadoOrigenDistintoDeDestino();
}
