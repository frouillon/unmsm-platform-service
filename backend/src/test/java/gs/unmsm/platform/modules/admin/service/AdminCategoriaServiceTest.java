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
 * Pruebas unitarias de AdminCategoriaService.
 * Técnicas: PE (normalización, unicidad, borrado, filtros), AVL (límites/nulos), TD (área activa/inactiva, dependencias), CE (carrera concurrente).
 */
@ExtendWith(MockitoExtension.class)
class AdminCategoriaServiceTest {

    @Mock CategoriaRepository categorias;
    @Mock AreaRepository areas;
    @Mock SolicitudRepository solicitudes;

    @InjectMocks AdminCategoriaService service;

    @Test
    void listarOrdenaAlfabeticamenteConFiltrosYConteosAgrupados() {
        Area ti = Area.builder().id(3L).nombre("Tecnologías de la información").activo(true).build();
        Area servicios = Area.builder().id(5L).nombre("Servicios generales").activo(false).build();

        Categoria soporte = Categoria.builder()
                .id(2L).nombre("Soporte informático").area(ti).requiereUbicacion(false).activo(true).build();
        Categoria audio = Categoria.builder()
                .id(1L).nombre("Áudio y proyectores").descripcion("Equipos multimedia").area(servicios)
                .requiereUbicacion(true).activo(false).build();

        when(categorias.buscarAdmin(null, null)).thenReturn(List.of(soporte, audio));
        when(solicitudes.contarPorCategoria()).thenReturn(List.<Object[]>of(new Object[]{2L, 7L}));

        List<CategoriaAdminResponse> resultado = service.listar(null, null);

        assertThat(resultado).extracting(CategoriaAdminResponse::nombre)
                .containsExactly("Áudio y proyectores", "Soporte informático");
        assertThat(resultado.get(0).areaActiva()).isFalse();
        assertThat(resultado.get(0).requiereUbicacion()).isTrue();
        assertThat(resultado.get(0).activo()).isFalse();
        assertThat(resultado.get(0).solicitudesCount()).isEqualTo(0L);
        assertThat(resultado.get(1).areaId()).isEqualTo(3L);
        assertThat(resultado.get(1).areaActiva()).isTrue();
        assertThat(resultado.get(1).solicitudesCount()).isEqualTo(7L);
    }

    @Test
    void crearNormalizaCamposYAplicaDefaults() {
        Area ti = Area.builder().id(3L).nombre("Tecnologías de la información").activo(true).build();
        GuardarCategoriaRequest req = new GuardarCategoriaRequest("  Conectividad Wi-Fi  ", "   ", 3L, null, null);
        assertThat(req.nombre()).isEqualTo("Conectividad Wi-Fi");
        assertThat(req.descripcion()).isNull();

        when(areas.findById(3L)).thenReturn(Optional.of(ti));
        when(categorias.existsByNombreIgnoreCase("Conectividad Wi-Fi")).thenReturn(false);
        when(categorias.saveAndFlush(any(Categoria.class))).thenAnswer(inv -> {
            Categoria guardada = inv.getArgument(0);
            guardada.setId(20L);
            return guardada;
        });

        CategoriaAdminResponse respuesta = service.crear(req);

        ArgumentCaptor<Categoria> captor = ArgumentCaptor.forClass(Categoria.class);
        verify(categorias).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getActivo()).isTrue();
        assertThat(captor.getValue().getRequiereUbicacion()).isFalse();
        assertThat(respuesta.id()).isEqualTo(20L);
        assertThat(respuesta.areaId()).isEqualTo(3L);
        assertThat(respuesta.areaNombre()).isEqualTo("Tecnologías de la información");
        assertThat(respuesta.requiereUbicacion()).isFalse();
        assertThat(respuesta.activo()).isTrue();
    }

    @Test
    void crearRechazaAreaInexistenteCon404YAreaInactivaCon400() {
        when(areas.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.crear(new GuardarCategoriaRequest("Nueva", null, 999L, false, true)))
                .isInstanceOf(ResourceNotFoundException.class);

        Area inactiva = Area.builder().id(8L).nombre("Cerrada").activo(false).build();
        when(areas.findById(8L)).thenReturn(Optional.of(inactiva));
        assertThatThrownBy(() -> service.crear(new GuardarCategoriaRequest("Nueva", null, 8L, false, true)))
                .isInstanceOf(FieldValidationException.class)
                .satisfies(ex -> assertThat(((FieldValidationException) ex).getFields()).containsKey("areaId"));
        verify(categorias, never()).saveAndFlush(any());
    }

    @Test
    void crearRechazaNombreDuplicadoYTraduceCarreraDeIntegridadA409() {
        Area ti = Area.builder().id(3L).nombre("TI").activo(true).build();
        when(areas.findById(3L)).thenReturn(Optional.of(ti));
        when(categorias.existsByNombreIgnoreCase("Redes")).thenReturn(true);

        assertThatThrownBy(() -> service.crear(new GuardarCategoriaRequest("Redes", null, 3L, false, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Ya existe una categoría");
        verify(categorias, never()).saveAndFlush(any());

        when(categorias.existsByNombreIgnoreCase("Laboratorios")).thenReturn(false);
        when(categorias.saveAndFlush(any(Categoria.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> service.crear(new GuardarCategoriaRequest("Laboratorios", null, 3L, true, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Ya existe una categoría");
    }

    @Test
    void actualizarConservaBanderasNulasYRechazaColisionConOtraCategoria() {
        Area anterior = Area.builder().id(1L).nombre("Mantenimiento").activo(true).build();
        Area nuevaArea = Area.builder().id(3L).nombre("TI").activo(true).build();
        Categoria existente = Categoria.builder()
                .id(5L).nombre("Original").descripcion("Desc").area(anterior)
                .requiereUbicacion(true).activo(false).build();

        when(categorias.findConAreaById(5L)).thenReturn(Optional.of(existente));
        when(areas.findById(3L)).thenReturn(Optional.of(nuevaArea));
        when(categorias.existsByNombreIgnoreCaseAndIdNot("Actualizada", 5L)).thenReturn(false);
        when(categorias.saveAndFlush(existente)).thenReturn(existente);
        when(solicitudes.countByCategoriaId(5L)).thenReturn(4L);

        CategoriaAdminResponse actualizada = service.actualizar(
                5L, new GuardarCategoriaRequest(" Actualizada ", "Nueva desc", 3L, null, null));

        assertThat(actualizada.nombre()).isEqualTo("Actualizada");
        assertThat(actualizada.descripcion()).isEqualTo("Nueva desc");
        assertThat(actualizada.areaId()).isEqualTo(3L);
        assertThat(actualizada.requiereUbicacion()).isTrue();
        assertThat(actualizada.activo()).isFalse();
        assertThat(actualizada.solicitudesCount()).isEqualTo(4L);

        when(categorias.existsByNombreIgnoreCaseAndIdNot("Duplicada", 5L)).thenReturn(true);
        assertThatThrownBy(() -> service.actualizar(5L, new GuardarCategoriaRequest("Duplicada", null, 3L, false, true)))
                .isInstanceOf(BusinessRuleException.class);

        when(categorias.existsByNombreIgnoreCaseAndIdNot("Carrera", 5L)).thenReturn(false);
        when(categorias.saveAndFlush(existente)).thenThrow(new DataIntegrityViolationException("duplicate"));
        assertThatThrownBy(() -> service.actualizar(5L, new GuardarCategoriaRequest("Carrera", null, 3L, false, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Ya existe una categoría");
    }

    @Test
    void obtenerYCambiarEstadoLanzan404SiNoExiste() {
        when(categorias.findConAreaById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtener(999L))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.cambiarEstado(999L, new CambiarEstadoCategoriaRequest(false)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void eliminarBloqueaSiHaySolicitudesAsociadas() {
        Area ti = Area.builder().id(3L).nombre("TI").activo(true).build();
        Categoria usada = Categoria.builder().id(1L).nombre("Soporte").area(ti).activo(true).build();

        when(categorias.findConAreaById(1L)).thenReturn(Optional.of(usada));
        when(solicitudes.countByCategoriaId(1L)).thenReturn(1L);

        assertThatThrownBy(() -> service.eliminar(1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("1 solicitud asociada")
                .hasMessageContaining("Desactívala");
        verify(categorias, never()).delete(any());

        when(solicitudes.countByCategoriaId(1L)).thenReturn(3L);
        assertThatThrownBy(() -> service.eliminar(1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("3 solicitudes asociadas");
    }

    @Test
    void eliminarPermiteSinSolicitudesYTraduceFallaDeIntegridadConcurrente() {
        Area ti = Area.builder().id(3L).nombre("TI").activo(true).build();
        Categoria libre = Categoria.builder().id(7L).nombre("Temporal").area(ti).activo(true).build();

        when(categorias.findConAreaById(7L)).thenReturn(Optional.of(libre));
        when(solicitudes.countByCategoriaId(7L)).thenReturn(0L);

        service.eliminar(7L);
        verify(categorias).delete(libre);
        verify(categorias).flush();

        doThrow(new DataIntegrityViolationException("fk")).when(categorias).flush();
        assertThatThrownBy(() -> service.eliminar(7L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Desactívala");
    }
}
