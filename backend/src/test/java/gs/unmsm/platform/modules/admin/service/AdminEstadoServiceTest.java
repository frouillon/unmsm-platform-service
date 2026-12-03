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
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/*
 * Pruebas unitarias de AdminEstadoService.
 * Técnicas: PE (normalización, unicidad, estados sistema vs personalizados),
 * AVL (orden automático y tope 999, opcionales nulos),
 * TD (protección de atributos de sistema, integridad referencial en solicitud e historial),
 * CB y CE (carreras de integridad concurrente sin re-consultar repositorios).
 */
@ExtendWith(MockitoExtension.class)
class AdminEstadoServiceTest {

    @Mock EstadoRepository estados;
    @Mock SolicitudRepository solicitudes;
    @Mock HistorialEstadoRepository historial;

    @InjectMocks AdminEstadoService service;

    @Test
    void listarAgregaConteosDeSolicitudesEHistorialSinDobleConteo() {
        Estado pendiente = Estado.builder()
                .id(1L).codigo("PENDIENTE").nombre("Pendiente").descripcion("Inicial")
                .orden(1).esFinal(false).esSistema(true).activo(true).build();
        Estado enEspera = Estado.builder()
                .id(7L).codigo("EN_ESPERA").nombre("En espera").descripcion(null)
                .orden(7).esFinal(false).esSistema(false).activo(false).build();

        when(estados.listarTodosOrdenados()).thenReturn(List.of(pendiente, enEspera));
        when(solicitudes.contarPorEstado()).thenReturn(List.<Object[]>of(new Object[]{1L, 3L}));
        when(historial.contarPorEstadoDestino()).thenReturn(List.<Object[]>of(new Object[]{1L, 5L}));
        when(historial.contarPorEstadoOrigenDistintoDeDestino()).thenReturn(List.<Object[]>of(new Object[]{1L, 2L}));

        List<EstadoAdminResponse> resultado = service.listar();

        assertThat(resultado).extracting(EstadoAdminResponse::codigo).containsExactly("PENDIENTE", "EN_ESPERA");
        assertThat(resultado.get(0).solicitudesCount()).isEqualTo(3L);
        assertThat(resultado.get(0).historialCount()).isEqualTo(7L);
        assertThat(resultado.get(0).esSistema()).isTrue();
        assertThat(resultado.get(0).activo()).isTrue();
        assertThat(resultado.get(1).solicitudesCount()).isEqualTo(0L);
        assertThat(resultado.get(1).historialCount()).isEqualTo(0L);
        assertThat(resultado.get(1).esSistema()).isFalse();
        assertThat(resultado.get(1).activo()).isFalse();
    }

    @Test
    void obtenerDevuelveDetalleConConteosYLanza404SiNoExiste() {
        Estado pendiente = Estado.builder()
                .id(1L).codigo("PENDIENTE").nombre("Pendiente").orden(1)
                .esFinal(false).esSistema(true).activo(true).build();

        when(estados.findById(1L)).thenReturn(Optional.of(pendiente));
        when(solicitudes.countByEstadoId(1L)).thenReturn(4L);
        when(historial.contarPorEstado(1L)).thenReturn(9L);

        EstadoAdminResponse detalle = service.obtener(1L);
        assertThat(detalle.codigo()).isEqualTo("PENDIENTE");
        assertThat(detalle.solicitudesCount()).isEqualTo(4L);
        assertThat(detalle.historialCount()).isEqualTo(9L);

        when(estados.findById(999L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.obtener(999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("No encontramos el estado");
    }

    @Test
    void crearNormalizaCamposAsignaOrdenConTope999YFuerzaEsSistemaFalse() {
        GuardarEstadoRequest reqAuto = new GuardarEstadoRequest(
                "  en_espera  ", "  En espera  ", "   ", null, null, null);
        assertThat(reqAuto.codigo()).isEqualTo("EN_ESPERA");
        assertThat(reqAuto.nombre()).isEqualTo("En espera");
        assertThat(reqAuto.descripcion()).isNull();

        when(estados.existsByCodigoIgnoreCase("EN_ESPERA")).thenReturn(false);
        when(estados.existsByNombreIgnoreCase("En espera")).thenReturn(false);
        when(estados.maxOrden()).thenReturn(6);
        when(estados.saveAndFlush(any(Estado.class))).thenAnswer(inv -> {
            Estado e = inv.getArgument(0);
            e.setId(7L);
            return e;
        });

        EstadoAdminResponse creado = service.crear(reqAuto);

        ArgumentCaptor<Estado> captor = ArgumentCaptor.forClass(Estado.class);
        verify(estados).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getOrden()).isEqualTo(7);
        assertThat(captor.getValue().getEsFinal()).isFalse();
        assertThat(captor.getValue().getEsSistema()).isFalse();
        assertThat(captor.getValue().getActivo()).isTrue();
        assertThat(creado.id()).isEqualTo(7L);
        assertThat(creado.esSistema()).isFalse();
        assertThat(creado.orden()).isEqualTo(7);
        assertThat(creado.solicitudesCount()).isEqualTo(0L);
        assertThat(creado.historialCount()).isEqualTo(0L);

        // Orden explícito + esFinal=true + activo=false
        when(estados.existsByCodigoIgnoreCase("ANULADO")).thenReturn(false);
        when(estados.existsByNombreIgnoreCase("Anulado")).thenReturn(false);
        EstadoAdminResponse explicito = service.crear(new GuardarEstadoRequest(
                "ANULADO", "Anulado", "Cancelado por el área.", 15, true, false));
        assertThat(explicito.orden()).isEqualTo(15);
        assertThat(explicito.esFinal()).isTrue();
        assertThat(explicito.activo()).isFalse();
        assertThat(explicito.esSistema()).isFalse();

        // Tope 999 cuando maxOrden ya es 999
        when(estados.existsByCodigoIgnoreCase("TOPE")).thenReturn(false);
        when(estados.existsByNombreIgnoreCase("Tope")).thenReturn(false);
        when(estados.maxOrden()).thenReturn(999);
        EstadoAdminResponse tope = service.crear(new GuardarEstadoRequest(
                "TOPE", "Tope", null, null, false, true));
        assertThat(tope.orden()).isEqualTo(999);
    }

    @Test
    void crearRechazaDuplicadosYTraduceCarreraDeIntegridadSinReconsultarRepositorios() {
        when(estados.existsByCodigoIgnoreCase("PENDIENTE")).thenReturn(true);
        assertThatThrownBy(() -> service.crear(new GuardarEstadoRequest(
                "PENDIENTE", "Otro", null, 7, false, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("código \"PENDIENTE\"");
        verify(estados, never()).saveAndFlush(any());

        when(estados.existsByCodigoIgnoreCase("OTRO_COD")).thenReturn(false);
        when(estados.existsByNombreIgnoreCase("Pendiente")).thenReturn(true);
        assertThatThrownBy(() -> service.crear(new GuardarEstadoRequest(
                "OTRO_COD", "Pendiente", null, 7, false, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("nombre \"Pendiente\"");
        verify(estados, never()).saveAndFlush(any());

        when(estados.existsByCodigoIgnoreCase("CARRERA")).thenReturn(false);
        when(estados.existsByNombreIgnoreCase("Carrera")).thenReturn(false);
        when(estados.saveAndFlush(any(Estado.class))).thenThrow(new DataIntegrityViolationException("dup"));
        assertThatThrownBy(() -> service.crear(new GuardarEstadoRequest(
                "CARRERA", "Carrera", null, 8, false, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Ya existe un estado con el mismo código o nombre.");
        verifyNoMoreInteractions(estados);
    }

    @Test
    void actualizarEstadoSistemaPermiteSoloDescripcionYRechazaAtributosProtegidos() {
        Estado cerrado = Estado.builder()
                .id(6L).codigo("CERRADO").nombre("Cerrado").descripcion("Original")
                .orden(6).esFinal(true).esSistema(true).activo(true).build();

        when(estados.findById(6L)).thenReturn(Optional.of(cerrado));
        when(estados.saveAndFlush(cerrado)).thenReturn(cerrado);
        when(solicitudes.countByEstadoId(6L)).thenReturn(2L);
        when(historial.contarPorEstado(6L)).thenReturn(2L);

        // Permite actualizar descripción con opcionales nulos (tratados como sin cambios)
        EstadoAdminResponse actualizado = service.actualizar(6L, new GuardarEstadoRequest(
                "cerrado", "Cerrado", "  Nueva descripción  ", null, null, null));
        assertThat(actualizado.descripcion()).isEqualTo("Nueva descripción");
        assertThat(actualizado.codigo()).isEqualTo("CERRADO");
        assertThat(actualizado.orden()).isEqualTo(6);
        assertThat(actualizado.esFinal()).isTrue();
        assertThat(actualizado.activo()).isTrue();

        // Permite limpiar descripción (blanco -> null) pasando valores protegidos idénticos
        EstadoAdminResponse limpiado = service.actualizar(6L, new GuardarEstadoRequest(
                "CERRADO", "Cerrado", "   ", 6, true, true));
        assertThat(limpiado.descripcion()).isNull();

        // Rechaza cambio de código
        assertThatThrownBy(() -> service.actualizar(6L, new GuardarEstadoRequest(
                "CERRADO_2", "Cerrado", "Desc", 6, true, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("modificar el código");

        // Rechaza cambio de nombre (incluido cambio de mayúsculas/minúsculas)
        assertThatThrownBy(() -> service.actualizar(6L, new GuardarEstadoRequest(
                "CERRADO", "cerrado", "Desc", 6, true, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("modificar el nombre");

        // Rechaza cambio de orden
        assertThatThrownBy(() -> service.actualizar(6L, new GuardarEstadoRequest(
                "CERRADO", "Cerrado", "Desc", 7, true, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("modificar el orden");

        // Rechaza cambio de esFinal
        assertThatThrownBy(() -> service.actualizar(6L, new GuardarEstadoRequest(
                "CERRADO", "Cerrado", "Desc", 6, false, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("es final");

        // Rechaza desactivación vía PUT
        assertThatThrownBy(() -> service.actualizar(6L, new GuardarEstadoRequest(
                "CERRADO", "Cerrado", "Desc", 6, true, false)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("desactivar");
    }

    @Test
    void actualizarEstadoPersonalizadoConservaNulosYRechazaDuplicadosOCarrera() {
        Estado personalizado = Estado.builder()
                .id(7L).codigo("EN_ESPERA").nombre("En espera").descripcion("Vieja")
                .orden(7).esFinal(false).esSistema(false).activo(true).build();

        when(estados.findById(7L)).thenReturn(Optional.of(personalizado));
        when(estados.existsByCodigoIgnoreCaseAndIdNot("ESPERA_REP", 7L)).thenReturn(false);
        when(estados.existsByNombreIgnoreCaseAndIdNot("Espera de repuesto", 7L)).thenReturn(false);
        when(estados.saveAndFlush(personalizado)).thenReturn(personalizado);
        when(solicitudes.countByEstadoId(7L)).thenReturn(0L);
        when(historial.contarPorEstado(7L)).thenReturn(0L);

        // Opcionales nulos conservan orden, esFinal y activo actuales
        EstadoAdminResponse parcial = service.actualizar(7L, new GuardarEstadoRequest(
                "espera_rep", " Espera de repuesto ", "Nueva", null, null, null));
        assertThat(parcial.codigo()).isEqualTo("ESPERA_REP");
        assertThat(parcial.nombre()).isEqualTo("Espera de repuesto");
        assertThat(parcial.orden()).isEqualTo(7);
        assertThat(parcial.esFinal()).isFalse();
        assertThat(parcial.activo()).isTrue();

        // Con opcionales explícitos actualiza todos los campos
        EstadoAdminResponse completo = service.actualizar(7L, new GuardarEstadoRequest(
                "ESPERA_REP", "Espera de repuesto", "Actualizada", 12, true, false));
        assertThat(completo.orden()).isEqualTo(12);
        assertThat(completo.esFinal()).isTrue();
        assertThat(completo.activo()).isFalse();

        // Código duplicado
        when(estados.existsByCodigoIgnoreCaseAndIdNot("PENDIENTE", 7L)).thenReturn(true);
        assertThatThrownBy(() -> service.actualizar(7L, new GuardarEstadoRequest(
                "PENDIENTE", "Espera de repuesto", null, 12, true, false)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("código \"PENDIENTE\"");

        // Nombre duplicado
        when(estados.existsByCodigoIgnoreCaseAndIdNot("ESPERA_REP", 7L)).thenReturn(false);
        when(estados.existsByNombreIgnoreCaseAndIdNot("Pendiente", 7L)).thenReturn(true);
        assertThatThrownBy(() -> service.actualizar(7L, new GuardarEstadoRequest(
                "ESPERA_REP", "Pendiente", null, 12, true, false)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("nombre \"Pendiente\"");

        // Carrera concurrente sin re-consultar repositorios
        when(estados.existsByCodigoIgnoreCaseAndIdNot("CARRERA_UPD", 7L)).thenReturn(false);
        when(estados.existsByNombreIgnoreCaseAndIdNot("Carrera Upd", 7L)).thenReturn(false);
        when(estados.saveAndFlush(personalizado)).thenThrow(new DataIntegrityViolationException("dup"));
        assertThatThrownBy(() -> service.actualizar(7L, new GuardarEstadoRequest(
                "CARRERA_UPD", "Carrera Upd", null, 12, false, true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Ya existe un estado con el mismo código o nombre.");
        verifyNoMoreInteractions(estados);
    }

    @Test
    void cambiarEstadoRechazaEstadosSistemaYActualizaPersonalizados() {
        Estado sistema = Estado.builder()
                .id(1L).codigo("PENDIENTE").nombre("Pendiente").orden(1)
                .esFinal(false).esSistema(true).activo(true).build();
        Estado personalizado = Estado.builder()
                .id(7L).codigo("EN_ESPERA").nombre("En espera").orden(7)
                .esFinal(false).esSistema(false).activo(true).build();

        when(estados.findById(1L)).thenReturn(Optional.of(sistema));
        assertThatThrownBy(() -> service.cambiarEstado(1L, new CambiarEstadoCatalogoRequest(false)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("No se puede desactivar ni modificar la disponibilidad de un estado base del ciclo de vida.");
        assertThatThrownBy(() -> service.cambiarEstado(1L, new CambiarEstadoCatalogoRequest(true)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("No se puede desactivar ni modificar la disponibilidad de un estado base del ciclo de vida.");
        verify(estados, never()).saveAndFlush(any());

        when(estados.findById(7L)).thenReturn(Optional.of(personalizado));
        when(estados.saveAndFlush(personalizado)).thenReturn(personalizado);
        when(solicitudes.countByEstadoId(7L)).thenReturn(0L);
        when(historial.contarPorEstado(7L)).thenReturn(0L);

        EstadoAdminResponse desactivado = service.cambiarEstado(7L, new CambiarEstadoCatalogoRequest(false));
        assertThat(desactivado.activo()).isFalse();

        EstadoAdminResponse reactivado = service.cambiarEstado(7L, new CambiarEstadoCatalogoRequest(true));
        assertThat(reactivado.activo()).isTrue();
    }

    @Test
    void eliminarRechazaSistemaYReferenciasYPermiteEliminarPersonalizadoLibre() {
        Estado sistema = Estado.builder()
                .id(1L).codigo("PENDIENTE").nombre("Pendiente").orden(1)
                .esFinal(false).esSistema(true).activo(true).build();
        Estado personalizado = Estado.builder()
                .id(7L).codigo("EN_ESPERA").nombre("En espera").orden(7)
                .esFinal(false).esSistema(false).activo(true).build();

        when(estados.findById(1L)).thenReturn(Optional.of(sistema));
        assertThatThrownBy(() -> service.eliminar(1L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("No se puede eliminar un estado base del ciclo de vida.");
        verify(estados, never()).delete(any());

        when(estados.findById(7L)).thenReturn(Optional.of(personalizado));

        // Solo solicitudes (1)
        when(solicitudes.countByEstadoId(7L)).thenReturn(1L);
        when(historial.contarPorEstado(7L)).thenReturn(0L);
        assertThatThrownBy(() -> service.eliminar(7L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("No se puede eliminar el estado porque está referenciado por 1 solicitud. Desactívalo en su lugar.");

        // Solo historial (1)
        when(solicitudes.countByEstadoId(7L)).thenReturn(0L);
        when(historial.contarPorEstado(7L)).thenReturn(1L);
        assertThatThrownBy(() -> service.eliminar(7L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("No se puede eliminar el estado porque está referenciado por 1 movimiento de historial. Desactívalo en su lugar.");

        // Ambos (plural)
        when(solicitudes.countByEstadoId(7L)).thenReturn(2L);
        when(historial.contarPorEstado(7L)).thenReturn(3L);
        assertThatThrownBy(() -> service.eliminar(7L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("No se puede eliminar el estado porque está referenciado por 2 solicitudes y 3 movimientos de historial. Desactívalo en su lugar.");

        // Sin referencias -> elimina con éxito
        when(solicitudes.countByEstadoId(7L)).thenReturn(0L);
        when(historial.contarPorEstado(7L)).thenReturn(0L);
        service.eliminar(7L);
        verify(estados).delete(personalizado);
        verify(estados).flush();

        // Carrera FK concurrente al hacer flush -> 409
        doThrow(new DataIntegrityViolationException("fk")).when(estados).flush();
        assertThatThrownBy(() -> service.eliminar(7L))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("No se puede eliminar el estado porque está referenciado por solicitudes o historial. Desactívalo en su lugar.");
    }
}
