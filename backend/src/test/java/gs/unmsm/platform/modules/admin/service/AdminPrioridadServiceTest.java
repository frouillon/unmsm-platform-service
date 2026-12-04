package gs.unmsm.platform.modules.admin.service;

import gs.unmsm.platform.common.exception.BusinessRuleException;
import gs.unmsm.platform.common.exception.ResourceNotFoundException;
import gs.unmsm.platform.modules.admin.dto.CambiarEstadoPrioridadRequest;
import gs.unmsm.platform.modules.admin.dto.GuardarPrioridadRequest;
import gs.unmsm.platform.modules.admin.dto.PrioridadAdminResponse;
import gs.unmsm.platform.modules.solicitud.model.Prioridad;
import gs.unmsm.platform.modules.solicitud.repository.PrioridadRepository;
import gs.unmsm.platform.modules.solicitud.repository.SolicitudRepository;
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
 * Pruebas unitarias de AdminPrioridadService.
 * Técnicas: PE (normalización, unicidad, borrado), AVL (orden automático y tope 999, nulos),
 * TD (última prioridad activa, dependencias), CB y CE (carrera de integridad concurrente).
 */
@ExtendWith(MockitoExtension.class)
class AdminPrioridadServiceTest {

    @Mock PrioridadRepository prioridades;
    @Mock SolicitudRepository solicitudes;

    @InjectMocks AdminPrioridadService service;

    @Test
    void listarDevuelvePrioridadesOrdenadasConConteosAgrupados() {
        Prioridad urgente = Prioridad.builder()
                .id(1L).nombre("Urgente").slaDias(1).diasHabiles(false).orden(1).activo(true).build();
        Prioridad baja = Prioridad.builder()
                .id(4L).nombre("Baja").slaDias(14).diasHabiles(true).orden(4).activo(false).build();

        when(prioridades.listarTodasOrdenadas()).thenReturn(List.of(urgente, baja));
        when(solicitudes.contarPorPrioridad()).thenReturn(List.<Object[]>of(new Object[]{1L, 6L}));

        List<PrioridadAdminResponse> resultado = service.listar();

        assertThat(resultado).extracting(PrioridadAdminResponse::nombre).containsExactly("Urgente", "Baja");
        assertThat(resultado.get(0).slaDias()).isEqualTo(1);
        assertThat(resultado.get(0).diasHabiles()).isFalse();
        assertThat(resultado.get(0).orden()).isEqualTo(1);
        assertThat(resultado.get(0).activo()).isTrue();
        assertThat(resultado.get(0).solicitudesCount()).isEqualTo(6L);
        assertThat(resultado.get(1).activo()).isFalse();
        assertThat(resultado.get(1).solicitudesCount()).isEqualTo(0L);
    }

    @Test
    void crearNormalizaNombreAsignaOrdenAutomaticoYRespetaTope999() {
        GuardarPrioridadRequest req = new GuardarPrioridadRequest("  Crítica  ", 2, false, null, null);
        assertThat(req.nombre()).isEqualTo("Crítica");

        when(prioridades.existsByNombreIgnoreCase("Crítica")).thenReturn(false);
        when(prioridades.maxOrden()).thenReturn(4);
        when(prioridades.saveAndFlush(any(Prioridad.class))).thenAnswer(inv -> {
            Prioridad guardada = inv.getArgument(0);
            guardada.setId(10L);
            return guardada;
        });

        PrioridadAdminResponse creada = service.crear(req);

        ArgumentCaptor<Prioridad> captor = ArgumentCaptor.forClass(Prioridad.class);
        verify(prioridades).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getOrden()).isEqualTo(5);
        assertThat(captor.getValue().getActivo()).isTrue();
        assertThat(creada.id()).isEqualTo(10L);
        assertThat(creada.orden()).isEqualTo(5);
        assertThat(creada.activo()).isTrue();
        assertThat(creada.solicitudesCount()).isEqualTo(0L);

        // Borde: si maxOrden ya es 999, el orden automático queda acotado a 999 (sin violar @Max(999))
        when(prioridades.existsByNombreIgnoreCase("Tope")).thenReturn(false);
        when(prioridades.maxOrden()).thenReturn(999);
        PrioridadAdminResponse tope = service.crear(new GuardarPrioridadRequest("Tope", 5, true, null, true));
        assertThat(tope.orden()).isEqualTo(999);
    }

    @Test
    void crearRechazaNombreDuplicadoYTraduceCarreraDeIntegridadA409() {
        when(prioridades.existsByNombreIgnoreCase("Urgente")).thenReturn(true);
        assertThatThrownBy(() -> service.crear(new GuardarPrioridadRequest("Urgente", 1, false, 1, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Ya existe una prioridad");
        verify(prioridades, never()).saveAndFlush(any());

        when(prioridades.existsByNombreIgnoreCase("Express")).thenReturn(false);
        when(prioridades.saveAndFlush(any(Prioridad.class))).thenThrow(new DataIntegrityViolationException("dup"));
        assertThatThrownBy(() -> service.crear(new GuardarPrioridadRequest("Express", 1, false, 1, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Ya existe una prioridad");
    }

    @Test
    void actualizarConservaOrdenYActivoNulosBloqueaUltimaActivaYRechazaColision() {
        Prioridad existente = Prioridad.builder()
                .id(2L).nombre("Alta").slaDias(3).diasHabiles(true).orden(2).activo(true).build();
        Prioridad otraActiva = Prioridad.builder()
                .id(3L).nombre("Media").slaDias(7).diasHabiles(true).orden(3).activo(true).build();

        when(prioridades.findById(2L)).thenReturn(Optional.of(existente));
        when(prioridades.existsByNombreIgnoreCaseAndIdNot("Alta priorizada", 2L)).thenReturn(false);
        when(prioridades.saveAndFlush(existente)).thenReturn(existente);
        when(solicitudes.countByPrioridadId(2L)).thenReturn(3L);

        PrioridadAdminResponse actualizada = service.actualizar(
                2L, new GuardarPrioridadRequest(" Alta priorizada ", 2, false, null, null));

        assertThat(actualizada.nombre()).isEqualTo("Alta priorizada");
        assertThat(actualizada.slaDias()).isEqualTo(2);
        assertThat(actualizada.diasHabiles()).isFalse();
        assertThat(actualizada.orden()).isEqualTo(2);
        assertThat(actualizada.activo()).isTrue();
        assertThat(actualizada.solicitudesCount()).isEqualTo(3L);

        // Si intenta pasar a activo=false siendo la única activa -> 409
        when(prioridades.existsByNombreIgnoreCaseAndIdNot("Alta priorizada", 2L)).thenReturn(false);
        when(prioridades.findActivasParaActualizar()).thenReturn(List.of(existente));
        assertThatThrownBy(() -> service.actualizar(
                2L, new GuardarPrioridadRequest("Alta priorizada", 2, false, 2, false)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("última prioridad activa");

        // Si existe otra prioridad activa, sí permite desactivar vía PUT
        when(prioridades.findActivasParaActualizar()).thenReturn(List.of(existente, otraActiva));
        PrioridadAdminResponse desactivada = service.actualizar(
                2L, new GuardarPrioridadRequest("Alta priorizada", 2, false, 5, false));
        assertThat(desactivada.activo()).isFalse();
        assertThat(desactivada.orden()).isEqualTo(5);

        // Colisión de nombre contra otra prioridad -> 409
        when(prioridades.existsByNombreIgnoreCaseAndIdNot("Media", 2L)).thenReturn(true);
        assertThatThrownBy(() -> service.actualizar(2L, new GuardarPrioridadRequest("Media", 2, true, 5, false)))
                .isInstanceOf(BusinessRuleException.class);

        // Carrera de unicidad concurrente al hacer saveAndFlush en actualizar -> 409
        when(prioridades.existsByNombreIgnoreCaseAndIdNot("Carrera", 2L)).thenReturn(false);
        when(prioridades.saveAndFlush(existente)).thenThrow(new DataIntegrityViolationException("dup"));
        assertThatThrownBy(() -> service.actualizar(2L, new GuardarPrioridadRequest("Carrera", 2, true, 5, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Ya existe una prioridad");
    }

    @Test
    void cambiarEstadoBloqueaUltimaActivaInclusoConLecturaPreviaDesactualizadaYEsIdempotenteSobreInactiva() {
        Prioridad unicaActiva = Prioridad.builder()
                .id(1L).nombre("Urgente").slaDias(1).diasHabiles(false).orden(1).activo(true).build();
        Prioridad yaInactiva = Prioridad.builder()
                .id(4L).nombre("Baja").slaDias(14).diasHabiles(true).orden(4).activo(false).build();

        when(prioridades.findById(1L)).thenReturn(Optional.of(unicaActiva));
        when(prioridades.findActivasParaActualizar()).thenReturn(List.of(unicaActiva));
        assertThatThrownBy(() -> service.cambiarEstado(1L, new CambiarEstadoPrioridadRequest(false)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("última prioridad activa");
        verify(prioridades, never()).saveAndFlush(any());

        // Si ya estaba inactiva y el bloqueo confirma que no está entre las activas, PATCH {activo: false} es idempotente
        when(prioridades.findById(4L)).thenReturn(Optional.of(yaInactiva));
        when(prioridades.findActivasParaActualizar()).thenReturn(List.of(unicaActiva));
        when(prioridades.saveAndFlush(yaInactiva)).thenReturn(yaInactiva);
        when(solicitudes.countByPrioridadId(4L)).thenReturn(0L);
        PrioridadAdminResponse respuesta = service.cambiarEstado(4L, new CambiarEstadoPrioridadRequest(false));
        assertThat(respuesta.activo()).isFalse();

        // Escenario TOCTOU: findById leyó activo=false, pero bajo PESSIMISTIC_WRITE ya es la única activa -> 409
        when(prioridades.findActivasParaActualizar()).thenReturn(List.of(yaInactiva));
        assertThatThrownBy(() -> service.cambiarEstado(4L, new CambiarEstadoPrioridadRequest(false)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("última prioridad activa");
    }

    @Test
    void obtenerYOperacionesSobreIdInexistenteLanzan404() {
        when(prioridades.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.obtener(999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.cambiarEstado(999L, new CambiarEstadoPrioridadRequest(false)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.eliminar(999L)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void eliminarBloqueaPorSolicitudesOUltimaActivaYPermiteBorrarInactivaOSinDependencias() {
        Prioridad usada = Prioridad.builder()
                .id(1L).nombre("Urgente").slaDias(1).diasHabiles(false).orden(1).activo(true).build();
        Prioridad inactivaLibre = Prioridad.builder()
                .id(4L).nombre("Temporal").slaDias(10).diasHabiles(true).orden(4).activo(false).build();

        // Con 1 y con varias solicitudes -> 409
        when(prioridades.findById(1L)).thenReturn(Optional.of(usada));
        when(solicitudes.countByPrioridadId(1L)).thenReturn(1L);
        assertThatThrownBy(() -> service.eliminar(1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("1 solicitud asociada")
                .hasMessageContaining("Desactívala");

        when(solicitudes.countByPrioridadId(1L)).thenReturn(4L);
        assertThatThrownBy(() -> service.eliminar(1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("4 solicitudes asociadas");

        // Sin solicitudes, pero siendo la última prioridad activa -> 409
        when(solicitudes.countByPrioridadId(1L)).thenReturn(0L);
        when(prioridades.findActivasParaActualizar()).thenReturn(List.of(usada));
        assertThatThrownBy(() -> service.eliminar(1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("última prioridad activa");
        verify(prioridades, never()).delete(any());

        // Escenario TOCTOU en eliminar: findById leyó activo=false, pero bajo bloqueo es la única activa -> 409
        when(prioridades.findById(4L)).thenReturn(Optional.of(inactivaLibre));
        when(solicitudes.countByPrioridadId(4L)).thenReturn(0L);
        when(prioridades.findActivasParaActualizar()).thenReturn(List.of(inactivaLibre));
        assertThatThrownBy(() -> service.eliminar(4L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("última prioridad activa");
        verify(prioridades, never()).delete(any());

        // Prioridad inactiva sin solicitudes y con otra activa confirmada bajo bloqueo -> permite eliminar
        when(prioridades.findActivasParaActualizar()).thenReturn(List.of(usada));
        service.eliminar(4L);
        verify(prioridades).delete(inactivaLibre);
        verify(prioridades).flush();

        // Carrera FK concurrente al hacer flush -> 409
        doThrow(new DataIntegrityViolationException("fk")).when(prioridades).flush();
        assertThatThrownBy(() -> service.eliminar(4L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Desactívala");
    }
}
