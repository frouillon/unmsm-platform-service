package gs.unmsm.platform.modules.admin.service;

import gs.unmsm.platform.common.exception.BusinessRuleException;
import gs.unmsm.platform.common.exception.ResourceNotFoundException;
import gs.unmsm.platform.modules.admin.dto.CambiarEstadoCatalogoRequest;
import gs.unmsm.platform.modules.admin.dto.EstadoAdminResponse;
import gs.unmsm.platform.modules.admin.dto.GuardarEstadoRequest;
import gs.unmsm.platform.modules.solicitud.model.Estado;
import gs.unmsm.platform.modules.solicitud.repository.EstadoRepository;
import gs.unmsm.platform.modules.solicitud.repository.SolicitudRepository;
import gs.unmsm.platform.modules.trazabilidad.repository.HistorialEstadoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminEstadoService {

    static final int ORDEN_MAX = 999;

    private final EstadoRepository estados;
    private final SolicitudRepository solicitudes;
    private final HistorialEstadoRepository historial;

    @Transactional(readOnly = true)
    public List<EstadoAdminResponse> listar() {
        Map<Long, Long> solicitudesPorEstado = mapearConteos(solicitudes.contarPorEstado());
        Map<Long, Long> historialPorEstado = mapearConteos(historial.contarPorEstadoDestino());
        sumarConteos(historialPorEstado, historial.contarPorEstadoOrigenDistintoDeDestino());

        return estados.listarTodosOrdenados().stream()
                .map(estado -> EstadoAdminResponse.from(
                        estado,
                        solicitudesPorEstado.getOrDefault(estado.getId(), 0L),
                        historialPorEstado.getOrDefault(estado.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public EstadoAdminResponse obtener(Long id) {
        return conConteos(buscar(id));
    }

    @Transactional
    public EstadoAdminResponse crear(GuardarEstadoRequest request) {
        if (estados.existsByCodigoIgnoreCase(request.codigo())) {
            throw codigoDuplicado(request.codigo());
        }
        if (estados.existsByNombreIgnoreCase(request.nombre())) {
            throw nombreDuplicado(request.nombre());
        }

        int ordenAsignado = request.orden() != null
                ? request.orden()
                : Math.min(estados.maxOrden() + 1, ORDEN_MAX);
        boolean esFinal = Boolean.TRUE.equals(request.esFinal());
        boolean activo = request.activo() == null || request.activo();

        Estado nuevo = Estado.builder()
                .codigo(request.codigo())
                .nombre(request.nombre())
                .descripcion(request.descripcion())
                .orden(ordenAsignado)
                .esFinal(esFinal)
                .esSistema(false)
                .activo(activo)
                .build();

        try {
            Estado guardado = estados.saveAndFlush(nuevo);
            log.info("Estado administrativo creado id={} codigo='{}' orden={} esFinal={} esSistema={} activo={}",
                    guardado.getId(), guardado.getCodigo(), guardado.getOrden(),
                    guardado.getEsFinal(), guardado.getEsSistema(), guardado.getActivo());
            return EstadoAdminResponse.from(guardado, 0L, 0L);
        } catch (DataIntegrityViolationException ex) {
            throw duplicadoGenerico();
        }
    }

    @Transactional
    public EstadoAdminResponse actualizar(Long id, GuardarEstadoRequest request) {
        Estado estado = buscar(id);

        if (Boolean.TRUE.equals(estado.getEsSistema())) {
            validarInmutabilidadSistema(estado, request);
            estado.setDescripcion(request.descripcion());
            Estado actualizado = estados.saveAndFlush(estado);
            log.info("Descripción de estado del sistema actualizada id={} codigo='{}'",
                    actualizado.getId(), actualizado.getCodigo());
            return conConteos(actualizado);
        }

        if (estados.existsByCodigoIgnoreCaseAndIdNot(request.codigo(), id)) {
            throw codigoDuplicado(request.codigo());
        }
        if (estados.existsByNombreIgnoreCaseAndIdNot(request.nombre(), id)) {
            throw nombreDuplicado(request.nombre());
        }

        estado.setCodigo(request.codigo());
        estado.setNombre(request.nombre());
        estado.setDescripcion(request.descripcion());
        if (request.orden() != null) {
            estado.setOrden(request.orden());
        }
        if (request.esFinal() != null) {
            estado.setEsFinal(request.esFinal());
        }
        if (request.activo() != null) {
            estado.setActivo(request.activo());
        }

        try {
            Estado actualizado = estados.saveAndFlush(estado);
            log.info("Estado administrativo actualizado id={} codigo='{}' orden={} esFinal={} esSistema={} activo={}",
                    actualizado.getId(), actualizado.getCodigo(), actualizado.getOrden(),
                    actualizado.getEsFinal(), actualizado.getEsSistema(), actualizado.getActivo());
            return conConteos(actualizado);
        } catch (DataIntegrityViolationException ex) {
            throw duplicadoGenerico();
        }
    }

    @Transactional
    public EstadoAdminResponse cambiarEstado(Long id, CambiarEstadoCatalogoRequest request) {
        Estado estado = buscar(id);
        if (Boolean.TRUE.equals(estado.getEsSistema())) {
            throw new BusinessRuleException(
                    "No se puede desactivar ni modificar la disponibilidad de un estado base del ciclo de vida.");
        }

        estado.setActivo(request.activo());
        Estado actualizado = estados.saveAndFlush(estado);
        log.info("Disponibilidad de estado administrativo actualizada id={} codigo='{}' activo={}",
                actualizado.getId(), actualizado.getCodigo(), actualizado.getActivo());
        return conConteos(actualizado);
    }

    @Transactional
    public void eliminar(Long id) {
        Estado estado = buscar(id);
        if (Boolean.TRUE.equals(estado.getEsSistema())) {
            throw new BusinessRuleException("No se puede eliminar un estado base del ciclo de vida.");
        }

        long cantSolicitudes = solicitudes.countByEstadoId(id);
        long cantHistorial = historial.contarPorEstado(id);
        if (cantSolicitudes > 0 || cantHistorial > 0) {
            throw new BusinessRuleException(mensajeEstadoReferenciado(cantSolicitudes, cantHistorial));
        }

        try {
            estados.delete(estado);
            estados.flush();
            log.info("Estado administrativo eliminado id={} codigo='{}'", id, estado.getCodigo());
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessRuleException(
                    "No se puede eliminar el estado porque está referenciado por solicitudes o historial. Desactívalo en su lugar.");
        }
    }

    private Estado buscar(Long id) {
        return estados.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No encontramos el estado solicitado."));
    }

    private void validarInmutabilidadSistema(Estado estado, GuardarEstadoRequest request) {
        if (!request.codigo().equalsIgnoreCase(estado.getCodigo())) {
            throw new BusinessRuleException("No se puede modificar el código de un estado base del ciclo de vida.");
        }
        if (!Objects.equals(estado.getNombre(), request.nombre())) {
            throw new BusinessRuleException("No se puede modificar el nombre de un estado base del ciclo de vida.");
        }
        if (request.orden() != null && !Objects.equals(estado.getOrden(), request.orden())) {
            throw new BusinessRuleException("No se puede modificar el orden de un estado base del ciclo de vida.");
        }
        if (request.esFinal() != null && !Objects.equals(Boolean.TRUE.equals(estado.getEsFinal()), request.esFinal())) {
            throw new BusinessRuleException("No se puede cambiar si un estado base del ciclo de vida es final.");
        }
        if (Boolean.FALSE.equals(request.activo())) {
            throw new BusinessRuleException("No se puede desactivar un estado base del ciclo de vida.");
        }
    }

    private EstadoAdminResponse conConteos(Estado estado) {
        return EstadoAdminResponse.from(
                estado,
                solicitudes.countByEstadoId(estado.getId()),
                historial.contarPorEstado(estado.getId()));
    }

    private static BusinessRuleException codigoDuplicado(String codigo) {
        return new BusinessRuleException("Ya existe un estado con el código \"" + codigo + "\".");
    }

    private static BusinessRuleException nombreDuplicado(String nombre) {
        return new BusinessRuleException("Ya existe un estado con el nombre \"" + nombre + "\".");
    }

    private static BusinessRuleException duplicadoGenerico() {
        return new BusinessRuleException("Ya existe un estado con el mismo código o nombre.");
    }

    private static String mensajeEstadoReferenciado(long cantSolicitudes, long cantHistorial) {
        String parteSolicitudes = cantSolicitudes > 0
                ? cantSolicitudes + (cantSolicitudes == 1 ? " solicitud" : " solicitudes")
                : null;
        String parteHistorial = cantHistorial > 0
                ? cantHistorial + (cantHistorial == 1 ? " movimiento de historial" : " movimientos de historial")
                : null;

        String detalle;
        if (parteSolicitudes != null && parteHistorial != null) {
            detalle = parteSolicitudes + " y " + parteHistorial;
        } else {
            detalle = parteSolicitudes != null ? parteSolicitudes : parteHistorial;
        }
        return "No se puede eliminar el estado porque está referenciado por " + detalle + ". Desactívalo en su lugar.";
    }

    private static Map<Long, Long> mapearConteos(List<Object[]> filas) {
        Map<Long, Long> mapa = new HashMap<>();
        sumarConteos(mapa, filas);
        return mapa;
    }

    private static void sumarConteos(Map<Long, Long> mapa, List<Object[]> filas) {
        if (filas == null) {
            return;
        }
        for (Object[] fila : filas) {
            if (fila[0] != null && fila[1] != null) {
                mapa.merge(((Number) fila[0]).longValue(), ((Number) fila[1]).longValue(), Long::sum);
            }
        }
    }
}
