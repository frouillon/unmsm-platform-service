package gs.unmsm.platform.modules.solicitud.repository;

import gs.unmsm.platform.modules.solicitud.model.Solicitud;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface SolicitudRepository extends JpaRepository<Solicitud, Long> {

    @EntityGraph(attributePaths = {"solicitante", "tecnico", "area", "categoria", "prioridad", "estado"})
    Optional<Solicitud> findByCodigo(String codigo);

    @EntityGraph(attributePaths = {"tecnico", "area", "categoria", "prioridad", "estado"})
    List<Solicitud> findBySolicitanteIdOrderByFechaCreacionDescIdDesc(Long solicitanteId);

    @EntityGraph(attributePaths = {"tecnico", "area", "categoria", "prioridad", "estado"})
    List<Solicitud> findByAreaIdOrderByFechaCreacionDescIdDesc(Long areaId);

    @EntityGraph(attributePaths = {"tecnico", "area", "categoria", "prioridad", "estado"})
    List<Solicitud> findByTecnicoIdOrderByFechaCreacionDescIdDesc(Long tecnicoId);

    @EntityGraph(attributePaths = {"tecnico", "area", "categoria", "prioridad", "estado"})
    List<Solicitud> findAllByOrderByFechaCreacionDescIdDesc();

    /** Solicitudes abiertas (ni Resuelto ni Cerrado) cuyo plazo vence antes de {@code limite}; usadas por las alertas de SLA. */
    @EntityGraph(attributePaths = {"area", "estado", "prioridad"})
    @Query("""
            select s from Solicitud s
            where s.estado.nombre not in ('Resuelto', 'Cerrado') and s.fechaVencimiento < :limite
            order by s.fechaVencimiento asc, s.id asc
            """)
    List<Solicitud> abiertasQueVencenAntesDe(@Param("limite") LocalDateTime limite);

    @Query("""
            select count(s) from Solicitud s
            where s.area.id = :areaId and s.estado.nombre not in ('Resuelto', 'Cerrado')
            """)
    long contarAbiertasDelArea(@Param("areaId") Long areaId);

    @Query("""
            select count(s) from Solicitud s
            where s.area.id = :areaId and s.estado.nombre not in ('Resuelto', 'Cerrado')
              and s.fechaVencimiento < :ahora
            """)
    long contarVencidasDelArea(@Param("areaId") Long areaId, @Param("ahora") LocalDateTime ahora);

    @Query("""
            select count(s) from Solicitud s
            where s.area.id = :areaId and s.estado.nombre not in ('Resuelto', 'Cerrado')
              and s.fechaVencimiento >= :desde and s.fechaVencimiento < :hasta
            """)
    long contarPorVencerDelArea(
            @Param("areaId") Long areaId,
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta);

    /** Solicitudes registradas en el rango [desde, hasta), opcionalmente de un área; base de los reportes. */
    @EntityGraph(attributePaths = {"tecnico", "area", "categoria", "prioridad", "estado"})
    @Query("""
            select s from Solicitud s
            where s.fechaCreacion >= :desde and s.fechaCreacion < :hasta
              and (:areaId is null or s.area.id = :areaId)
            order by s.fechaCreacion asc, s.id asc
            """)
    List<Solicitud> registradasEntre(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta,
            @Param("areaId") Long areaId);

    long countByAreaId(Long areaId);

    @Query("select s.area.id, count(s) from Solicitud s where s.area is not null group by s.area.id")
    List<Object[]> contarPorArea();

    long countByCategoriaId(Long categoriaId);

    @Query("select s.categoria.id, count(s) from Solicitud s where s.categoria is not null group by s.categoria.id")
    List<Object[]> contarPorCategoria();

    long countByPrioridadId(Long prioridadId);

    @Query("select s.prioridad.id, count(s) from Solicitud s where s.prioridad is not null group by s.prioridad.id")
    List<Object[]> contarPorPrioridad();

    long countByEstadoId(Long estadoId);

    @Query("select s.estado.id, count(s) from Solicitud s where s.estado is not null group by s.estado.id")
    List<Object[]> contarPorEstado();
}
