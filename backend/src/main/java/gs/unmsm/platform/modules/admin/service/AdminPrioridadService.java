package gs.unmsm.platform.modules.admin.service;

import gs.unmsm.platform.common.exception.BusinessRuleException;
import gs.unmsm.platform.common.exception.ResourceNotFoundException;
import gs.unmsm.platform.modules.admin.dto.CambiarEstadoPrioridadRequest;
import gs.unmsm.platform.modules.admin.dto.GuardarPrioridadRequest;
import gs.unmsm.platform.modules.admin.dto.PrioridadAdminResponse;
import gs.unmsm.platform.modules.solicitud.model.Prioridad;
import gs.unmsm.platform.modules.solicitud.repository.PrioridadRepository;
import gs.unmsm.platform.modules.solicitud.repository.SolicitudRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminPrioridadService {

    static final int ORDEN_MAX = 999;

    private final PrioridadRepository prioridades;
    private final SolicitudRepository solicitudes;

    @Transactional(readOnly = true)
    public List<PrioridadAdminResponse> listar() {
        Map<Long, Long> solicitudesPorPrioridad = mapearConteos(solicitudes.contarPorPrioridad());
        return prioridades.listarTodasOrdenadas().stream()
                .map(prioridad -> PrioridadAdminResponse.from(
                        prioridad,
                        solicitudesPorPrioridad.getOrDefault(prioridad.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public PrioridadAdminResponse obtener(Long id) {
        return conConteo(buscar(id));
    }

    @Transactional
    public PrioridadAdminResponse crear(GuardarPrioridadRequest request) {
        if (prioridades.existsByNombreIgnoreCase(request.nombre())) {
            throw nombreDuplicado(request.nombre());
        }

        int ordenAsignado = request.orden() != null
                ? request.orden()
                : Math.min(prioridades.maxOrden() + 1, ORDEN_MAX);
        boolean activo = request.activo() == null || request.activo();

        Prioridad nueva = Prioridad.builder()
                .nombre(request.nombre())
                .slaDias(request.slaDias())
                .diasHabiles(request.diasHabiles())
                .orden(ordenAsignado)
                .activo(activo)
                .build();

        try {
            Prioridad guardada = prioridades.saveAndFlush(nueva);
            log.info("Prioridad administrativa creada id={} nombre='{}' slaDias={} diasHabiles={} orden={} activo={}",
                    guardada.getId(), guardada.getNombre(), guardada.getSlaDias(),
                    guardada.getDiasHabiles(), guardada.getOrden(), guardada.getActivo());
            return PrioridadAdminResponse.from(guardada, 0L);
        } catch (DataIntegrityViolationException ex) {
            throw nombreDuplicado(request.nombre());
        }
    }

    @Transactional
    public PrioridadAdminResponse actualizar(Long id, GuardarPrioridadRequest request) {
        Prioridad prioridad = buscar(id);
        if (prioridades.existsByNombreIgnoreCaseAndIdNot(request.nombre(), id)) {
            throw nombreDuplicado(request.nombre());
        }

        if (Boolean.FALSE.equals(request.activo())) {
            validarNoEsUltimaActiva(id, "No se puede desactivar la última prioridad activa del sistema.");
        }

        prioridad.setNombre(request.nombre());
        prioridad.setSlaDias(request.slaDias());
        prioridad.setDiasHabiles(request.diasHabiles());
        if (request.orden() != null) {
            prioridad.setOrden(request.orden());
        }
        if (request.activo() != null) {
            prioridad.setActivo(request.activo());
        }

        try {
            Prioridad actualizada = prioridades.saveAndFlush(prioridad);
            log.info("Prioridad administrativa actualizada id={} nombre='{}' slaDias={} diasHabiles={} orden={} activo={}",
                    actualizada.getId(), actualizada.getNombre(), actualizada.getSlaDias(),
                    actualizada.getDiasHabiles(), actualizada.getOrden(), actualizada.getActivo());
            return conConteo(actualizada);
        } catch (DataIntegrityViolationException ex) {
            throw nombreDuplicado(request.nombre());
        }
    }

    @Transactional
    public PrioridadAdminResponse cambiarEstado(Long id, CambiarEstadoPrioridadRequest request) {
        Prioridad prioridad = buscar(id);
        if (Boolean.FALSE.equals(request.activo())) {
            validarNoEsUltimaActiva(id, "No se puede desactivar la última prioridad activa del sistema.");
        }

        prioridad.setActivo(request.activo());
        Prioridad actualizada = prioridades.saveAndFlush(prioridad);
        log.info("Estado de prioridad administrativa actualizado id={} activo={}",
                actualizada.getId(), actualizada.getActivo());
        return conConteo(actualizada);
    }

    @Transactional
    public void eliminar(Long id) {
        Prioridad prioridad = buscar(id);
        long cantSolicitudes = solicitudes.countByPrioridadId(id);

        if (cantSolicitudes > 0) {
            throw new BusinessRuleException(
                    "No se puede eliminar la prioridad porque tiene " + cantSolicitudes
                            + (cantSolicitudes == 1 ? " solicitud asociada" : " solicitudes asociadas")
                            + ". Desactívala en su lugar.");
        }

        validarNoEsUltimaActiva(id, "No se puede eliminar la última prioridad activa del sistema.");

        try {
            prioridades.delete(prioridad);
            prioridades.flush();
            log.info("Prioridad administrativa eliminada id={} nombre='{}'", id, prioridad.getNombre());
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessRuleException(
                    "No se puede eliminar la prioridad porque tiene solicitudes asociadas. Desactívala en su lugar.");
        }
    }

    private Prioridad buscar(Long id) {
        return prioridades.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No encontramos la prioridad solicitada."));
    }

    private void validarNoEsUltimaActiva(Long id, String mensaje) {
        List<Prioridad> activas = prioridades.findActivasParaActualizar();
        boolean esActiva = activas.stream().anyMatch(p -> id.equals(p.getId()));
        boolean existeOtraActiva = activas.stream().anyMatch(p -> !id.equals(p.getId()));
        if (esActiva && !existeOtraActiva) {
            throw new BusinessRuleException(mensaje);
        }
    }

    private PrioridadAdminResponse conConteo(Prioridad prioridad) {
        return PrioridadAdminResponse.from(prioridad, solicitudes.countByPrioridadId(prioridad.getId()));
    }

    private static BusinessRuleException nombreDuplicado(String nombre) {
        return new BusinessRuleException("Ya existe una prioridad con el nombre \"" + nombre + "\".");
    }

    private static Map<Long, Long> mapearConteos(List<Object[]> filas) {
        Map<Long, Long> mapa = new HashMap<>();
        if (filas == null) {
            return mapa;
        }
        for (Object[] fila : filas) {
            if (fila[0] != null && fila[1] != null) {
                mapa.put(((Number) fila[0]).longValue(), ((Number) fila[1]).longValue());
            }
        }
        return mapa;
    }
}
