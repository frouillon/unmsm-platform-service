package gs.unmsm.platform.modules.admin.service;

import gs.unmsm.platform.common.exception.BusinessRuleException;
import gs.unmsm.platform.common.exception.ResourceNotFoundException;
import gs.unmsm.platform.modules.admin.dto.AreaAdminResponse;
import gs.unmsm.platform.modules.admin.dto.CambiarEstadoAreaRequest;
import gs.unmsm.platform.modules.admin.dto.GuardarAreaRequest;
import gs.unmsm.platform.modules.solicitud.repository.CategoriaRepository;
import gs.unmsm.platform.modules.solicitud.repository.SolicitudRepository;
import gs.unmsm.platform.modules.usuario.model.Area;
import gs.unmsm.platform.modules.usuario.repository.AreaRepository;
import gs.unmsm.platform.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Collator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAreaService {

    private static final Locale LOCALE_PE = Locale.forLanguageTag("es-PE");

    private final AreaRepository areas;
    private final CategoriaRepository categorias;
    private final UsuarioRepository usuarios;
    private final SolicitudRepository solicitudes;

    @Transactional(readOnly = true)
    public List<AreaAdminResponse> listar() {
        Map<Long, Long> categoriasPorArea = mapearConteos(categorias.contarPorArea());
        Map<Long, Long> usuariosPorArea = mapearConteos(usuarios.contarPorArea());
        Map<Long, Long> solicitudesPorArea = mapearConteos(solicitudes.contarPorArea());

        Collator collator = Collator.getInstance(LOCALE_PE);
        collator.setStrength(Collator.PRIMARY);

        return areas.findAllByOrderByNombreAsc().stream()
                .sorted((a, b) -> collator.compare(a.getNombre(), b.getNombre()))
                .map(area -> AreaAdminResponse.from(
                        area,
                        categoriasPorArea.getOrDefault(area.getId(), 0L),
                        usuariosPorArea.getOrDefault(area.getId(), 0L),
                        solicitudesPorArea.getOrDefault(area.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public AreaAdminResponse obtener(Long id) {
        return conConteos(buscar(id));
    }

    @Transactional
    public AreaAdminResponse crear(GuardarAreaRequest request) {
        if (areas.existsByNombreIgnoreCase(request.nombre())) {
            throw nombreDuplicado(request.nombre());
        }

        Area nueva = Area.builder()
                .nombre(request.nombre())
                .descripcion(request.descripcion())
                .activo(request.activo() == null ? Boolean.TRUE : request.activo())
                .build();

        try {
            Area guardada = areas.saveAndFlush(nueva);
            log.info("Área administrativa creada id={} nombre='{}' activo={}",
                    guardada.getId(), guardada.getNombre(), guardada.getActivo());
            return AreaAdminResponse.from(guardada, 0L, 0L, 0L);
        } catch (DataIntegrityViolationException ex) {
            throw nombreDuplicado(request.nombre());
        }
    }

    @Transactional
    public AreaAdminResponse actualizar(Long id, GuardarAreaRequest request) {
        Area area = buscar(id);
        if (areas.existsByNombreIgnoreCaseAndIdNot(request.nombre(), id)) {
            throw nombreDuplicado(request.nombre());
        }

        area.setNombre(request.nombre());
        area.setDescripcion(request.descripcion());
        if (request.activo() != null) {
            area.setActivo(request.activo());
        }

        try {
            Area actualizada = areas.saveAndFlush(area);
            log.info("Área administrativa actualizada id={} nombre='{}' activo={}",
                    actualizada.getId(), actualizada.getNombre(), actualizada.getActivo());
            return conConteos(actualizada);
        } catch (DataIntegrityViolationException ex) {
            throw nombreDuplicado(request.nombre());
        }
    }

    @Transactional
    public AreaAdminResponse cambiarEstado(Long id, CambiarEstadoAreaRequest request) {
        Area area = buscar(id);
        area.setActivo(request.activo());
        Area actualizada = areas.saveAndFlush(area);
        log.info("Estado de área administrativa actualizado id={} activo={}",
                actualizada.getId(), actualizada.getActivo());
        return conConteos(actualizada);
    }

    @Transactional
    public void eliminar(Long id) {
        Area area = buscar(id);
        long cantCategorias = categorias.countByAreaId(id);
        long cantUsuarios = usuarios.countByAreaId(id);
        long cantSolicitudes = solicitudes.countByAreaId(id);

        if (cantCategorias > 0 || cantUsuarios > 0 || cantSolicitudes > 0) {
            throw new BusinessRuleException(mensajeDependencias(cantCategorias, cantUsuarios, cantSolicitudes));
        }

        try {
            areas.delete(area);
            areas.flush();
            log.info("Área administrativa eliminada id={} nombre='{}'", id, area.getNombre());
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessRuleException(
                    "No se puede eliminar el área porque tiene registros asociados. Desactívala en su lugar.");
        }
    }

    private Area buscar(Long id) {
        return areas.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No encontramos el área solicitada."));
    }

    private AreaAdminResponse conConteos(Area area) {
        Long id = area.getId();
        return AreaAdminResponse.from(
                area,
                categorias.countByAreaId(id),
                usuarios.countByAreaId(id),
                solicitudes.countByAreaId(id));
    }

    private static BusinessRuleException nombreDuplicado(String nombre) {
        return new BusinessRuleException("Ya existe un área con el nombre \"" + nombre + "\".");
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

    private static String mensajeDependencias(long cantCategorias, long cantUsuarios, long cantSolicitudes) {
        List<String> partes = new ArrayList<>();
        if (cantCategorias > 0) {
            partes.add(cantCategorias + (cantCategorias == 1 ? " categoría" : " categorías"));
        }
        if (cantUsuarios > 0) {
            partes.add(cantUsuarios + (cantUsuarios == 1 ? " usuario" : " usuarios"));
        }
        if (cantSolicitudes > 0) {
            partes.add(cantSolicitudes + (cantSolicitudes == 1 ? " solicitud" : " solicitudes"));
        }
        return "No se puede eliminar el área porque tiene " + String.join(", ", partes)
                + " asociados. Desactívala en su lugar.";
    }
}
