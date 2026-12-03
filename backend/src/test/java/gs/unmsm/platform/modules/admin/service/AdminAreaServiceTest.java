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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/*
 * Pruebas unitarias de AdminAreaService.
 * Técnicas: PE (normalización, unicidad, borrado), AVL (límites/nulos), TD (dependencias), CE (carrera concurrente).
 */
@ExtendWith(MockitoExtension.class)
class AdminAreaServiceTest {

    @Mock AreaRepository areas;
    @Mock CategoriaRepository categorias;
    @Mock UsuarioRepository usuarios;
    @Mock SolicitudRepository solicitudes;

    @InjectMocks AdminAreaService service;

    @Test
    void listarOrdenaAlfabeticamenteConConteosAgrupados() {
        Area z = Area.builder().id(2L).nombre("Zootecnia").activo(false).build();
        Area a = Area.builder().id(1L).nombre("área académica").descripcion("Apoyo académico").activo(true).build();

        when(areas.findAllByOrderByNombreAsc()).thenReturn(List.of(z, a));
        when(categorias.contarPorArea()).thenReturn(List.<Object[]>of(new Object[]{1L, 3L}));
        when(usuarios.contarPorArea()).thenReturn(List.<Object[]>of(new Object[]{1L, 2L}, new Object[]{2L, 1L}));
        when(solicitudes.contarPorArea()).thenReturn(List.<Object[]>of(new Object[]{1L, 5L}));

        List<AreaAdminResponse> resultado = service.listar();

        assertThat(resultado).extracting(AreaAdminResponse::nombre).containsExactly("área académica", "Zootecnia");
        assertThat(resultado.get(0).categoriasCount()).isEqualTo(3L);
        assertThat(resultado.get(0).usuariosCount()).isEqualTo(2L);
        assertThat(resultado.get(0).solicitudesCount()).isEqualTo(5L);
        assertThat(resultado.get(1).activo()).isFalse();
        assertThat(resultado.get(1).usuariosCount()).isEqualTo(1L);
    }

    @Test
    void crearNormalizaNombreYDescripcionYActivaPorDefecto() {
        GuardarAreaRequest req = new GuardarAreaRequest("  Bienestar universitario  ", "   ", null);
        assertThat(req.nombre()).isEqualTo("Bienestar universitario");
        assertThat(req.descripcion()).isNull();

        when(areas.existsByNombreIgnoreCase("Bienestar universitario")).thenReturn(false);
        when(areas.saveAndFlush(any(Area.class))).thenAnswer(inv -> {
            Area guardada = inv.getArgument(0);
            guardada.setId(15L);
            return guardada;
        });

        AreaAdminResponse respuesta = service.crear(req);

        ArgumentCaptor<Area> captor = ArgumentCaptor.forClass(Area.class);
        verify(areas).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getActivo()).isTrue();
        assertThat(respuesta.id()).isEqualTo(15L);
        assertThat(respuesta.nombre()).isEqualTo("Bienestar universitario");
        assertThat(respuesta.descripcion()).isNull();
        assertThat(respuesta.activo()).isTrue();
    }

    @Test
    void crearRechazaNombreDuplicadoYTraduceCarreraDeIntegridadA409() {
        when(areas.existsByNombreIgnoreCase("Biblioteca")).thenReturn(true);

        assertThatThrownBy(() -> service.crear(new GuardarAreaRequest("Biblioteca", null, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Ya existe un área");
        verify(areas, never()).saveAndFlush(any());

        when(areas.existsByNombreIgnoreCase("Comedor")).thenReturn(false);
        when(areas.saveAndFlush(any(Area.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> service.crear(new GuardarAreaRequest("Comedor", null, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Ya existe un área");
    }

    @Test
    void actualizarConservaActivoCuandoVieneNuloYRechazaColisionConOtraArea() {
        Area existente = Area.builder().id(5L).nombre("Original").descripcion("Desc").activo(false).build();
        when(areas.findById(5L)).thenReturn(Optional.of(existente));
        when(areas.existsByNombreIgnoreCaseAndIdNot("Actualizada", 5L)).thenReturn(false);
        when(areas.saveAndFlush(existente)).thenReturn(existente);
        when(categorias.countByAreaId(5L)).thenReturn(1L);
        when(usuarios.countByAreaId(5L)).thenReturn(0L);
        when(solicitudes.countByAreaId(5L)).thenReturn(2L);

        AreaAdminResponse actualizada = service.actualizar(5L, new GuardarAreaRequest(" Actualizada ", "Nueva", null));

        assertThat(actualizada.nombre()).isEqualTo("Actualizada");
        assertThat(actualizada.descripcion()).isEqualTo("Nueva");
        assertThat(actualizada.activo()).isFalse();
        assertThat(actualizada.categoriasCount()).isEqualTo(1L);
        assertThat(actualizada.solicitudesCount()).isEqualTo(2L);

        when(areas.existsByNombreIgnoreCaseAndIdNot("Otra", 5L)).thenReturn(true);
        assertThatThrownBy(() -> service.actualizar(5L, new GuardarAreaRequest("Otra", null, true)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void obtenerYCambiarEstadoLanzan404SiNoExiste() {
        when(areas.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtener(999L))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.cambiarEstado(999L, new CambiarEstadoAreaRequest(false)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void eliminarBloqueaSiHayCategoriasUsuariosOSolicitudes() {
        Area conCategorias = Area.builder().id(1L).nombre("TI").activo(true).build();
        when(areas.findById(1L)).thenReturn(Optional.of(conCategorias));
        when(categorias.countByAreaId(1L)).thenReturn(1L);
        when(usuarios.countByAreaId(1L)).thenReturn(2L);
        when(solicitudes.countByAreaId(1L)).thenReturn(0L);

        assertThatThrownBy(() -> service.eliminar(1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("1 categoría")
                .hasMessageContaining("2 usuarios")
                .hasMessageContaining("Desactívala");
        verify(areas, never()).delete(any());
    }

    @Test
    void eliminarPermiteSinDependenciasYTraduceFallaDeIntegridadConcurrente() {
        Area libre = Area.builder().id(7L).nombre("Temporal").activo(true).build();
        when(areas.findById(7L)).thenReturn(Optional.of(libre));
        when(categorias.countByAreaId(7L)).thenReturn(0L);
        when(usuarios.countByAreaId(7L)).thenReturn(0L);
        when(solicitudes.countByAreaId(7L)).thenReturn(0L);

        service.eliminar(7L);
        verify(areas).delete(libre);
        verify(areas).flush();

        doThrow(new DataIntegrityViolationException("fk")).when(areas).flush();
        assertThatThrownBy(() -> service.eliminar(7L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Desactívala");
    }
}
