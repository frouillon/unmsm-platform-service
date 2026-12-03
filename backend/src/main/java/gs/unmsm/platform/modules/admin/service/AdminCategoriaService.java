package gs.unmsm.platform.modules.admin.service;

import gs.unmsm.platform.common.exception.BusinessRuleException;
import gs.unmsm.platform.common.exception.FieldValidationException;
import gs.unmsm.platform.common.exception.ResourceNotFoundException;
import gs.unmsm.platform.modules.admin.dto.CambiarEstadoCategoriaRequest;
import gs.unmsm.platform.modules.admin.dto.CategoriaAdminResponse;
import gs.unmsm.platform.modules.admin.dto.GuardarCategoriaRequest;
import gs.unmsm.platform.modules.solicitud.model.Categoria;
import gs.unmsm.platform.modules.solicitud.repository.CategoriaRepository;
import gs.unmsm.platform.modules.solicitud.repository.SolicitudRepository;
import gs.unmsm.platform.modules.usuario.model.Area;
import gs.unmsm.platform.modules.usuario.repository.AreaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Collator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminCategoriaService {

    private static final Locale LOCALE_PE = Locale.forLanguageTag("es-PE");

    private final CategoriaRepository categorias;
    private final AreaRepository areas;
    private final SolicitudRepository solicitudes;

    @Transactional(readOnly = true)
    public List<CategoriaAdminResponse> listar(Long areaId, Boolean activo) {
        Map<Long, Long> solicitudesPorCategoria = mapearConteos(solicitudes.contarPorCategoria());

        Collator collator = Collator.getInstance(LOCALE_PE);
        collator.setStrength(Collator.PRIMARY);

        return categorias.buscarAdmin(areaId, activo).stream()
                .sorted((a, b) -> collator.compare(a.getNombre(), b.getNombre()))
                .map(categoria -> CategoriaAdminResponse.from(
                        categoria,
                        solicitudesPorCategoria.getOrDefault(categoria.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoriaAdminResponse obtener(Long id) {
        return conConteo(buscar(id));
    }

    @Transactional
    public CategoriaAdminResponse crear(GuardarCategoriaRequest request) {
        Area area = buscarAreaActiva(request.areaId());
        if (categorias.existsByNombreIgnoreCase(request.nombre())) {
            throw nombreDuplicado(request.nombre());
        }

        Categoria nueva = Categoria.builder()
                .nombre(request.nombre())
                .descripcion(request.descripcion())
                .area(area)
                .requiereUbicacion(Boolean.TRUE.equals(request.requiereUbicacion()))
                .activo(request.activo() == null ? Boolean.TRUE : request.activo())
                .build();

        try {
            Categoria guardada = categorias.saveAndFlush(nueva);
            log.info("Categoría administrativa creada id={} nombre='{}' areaId={} requiereUbicacion={} activo={}",
                    guardada.getId(), guardada.getNombre(), area.getId(),
                    guardada.exigeUbicacion(), guardada.getActivo());
            return CategoriaAdminResponse.from(guardada, 0L);
        } catch (DataIntegrityViolationException ex) {
            throw nombreDuplicado(request.nombre());
        }
    }

    @Transactional
    public CategoriaAdminResponse actualizar(Long id, GuardarCategoriaRequest request) {
        Categoria categoria = buscar(id);
        Area area = buscarAreaActiva(request.areaId());
        if (categorias.existsByNombreIgnoreCaseAndIdNot(request.nombre(), id)) {
            throw nombreDuplicado(request.nombre());
        }

        categoria.setNombre(request.nombre());
        categoria.setDescripcion(request.descripcion());
        categoria.setArea(area);
        if (request.requiereUbicacion() != null) {
            categoria.setRequiereUbicacion(request.requiereUbicacion());
        }
        if (request.activo() != null) {
            categoria.setActivo(request.activo());
        }

        try {
            Categoria actualizada = categorias.saveAndFlush(categoria);
            log.info("Categoría administrativa actualizada id={} nombre='{}' areaId={} requiereUbicacion={} activo={}",
                    actualizada.getId(), actualizada.getNombre(), area.getId(),
                    actualizada.exigeUbicacion(), actualizada.getActivo());
            return conConteo(actualizada);
        } catch (DataIntegrityViolationException ex) {
            throw nombreDuplicado(request.nombre());
        }
    }

    @Transactional
    public CategoriaAdminResponse cambiarEstado(Long id, CambiarEstadoCategoriaRequest request) {
        Categoria categoria = buscar(id);
        categoria.setActivo(request.activo());
        Categoria actualizada = categorias.saveAndFlush(categoria);
        log.info("Estado de categoría administrativa actualizado id={} activo={}",
                actualizada.getId(), actualizada.getActivo());
        return conConteo(actualizada);
    }

    @Transactional
    public void eliminar(Long id) {
        Categoria categoria = buscar(id);
        long cantSolicitudes = solicitudes.countByCategoriaId(id);

        if (cantSolicitudes > 0) {
            throw new BusinessRuleException(
                    "No se puede eliminar la categoría porque tiene " + cantSolicitudes
                            + (cantSolicitudes == 1 ? " solicitud asociada" : " solicitudes asociadas")
                            + ". Desactívala en su lugar.");
        }

        try {
            categorias.delete(categoria);
            categorias.flush();
            log.info("Categoría administrativa eliminada id={} nombre='{}'", id, categoria.getNombre());
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessRuleException(
                    "No se puede eliminar la categoría porque tiene solicitudes asociadas. Desactívala en su lugar.");
        }
    }

    private Categoria buscar(Long id) {
        return categorias.findConAreaById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No encontramos la categoría solicitada."));
    }

    private Area buscarAreaActiva(Long areaId) {
        Area area = areas.findById(areaId)
                .orElseThrow(() -> new ResourceNotFoundException("No encontramos el área responsable seleccionada."));
        if (!Boolean.TRUE.equals(area.getActivo())) {
            throw new FieldValidationException("areaId", "El área responsable seleccionada está inactiva.");
        }
        return area;
    }

    private CategoriaAdminResponse conConteo(Categoria categoria) {
        return CategoriaAdminResponse.from(categoria, solicitudes.countByCategoriaId(categoria.getId()));
    }

    private static BusinessRuleException nombreDuplicado(String nombre) {
        return new BusinessRuleException("Ya existe una categoría con el nombre \"" + nombre + "\".");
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
