package gs.unmsm.platform.modules.admin.controller;

import gs.unmsm.platform.modules.admin.dto.CambiarEstadoPrioridadRequest;
import gs.unmsm.platform.modules.admin.dto.GuardarPrioridadRequest;
import gs.unmsm.platform.modules.admin.dto.PrioridadAdminResponse;
import gs.unmsm.platform.modules.admin.service.AdminPrioridadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/admin/prioridades")
@Tag(name = "Administración · Catálogos",
        description = "Gestión administrativa de áreas responsables, categorías, prioridades y estados.")
@PreAuthorize("hasRole('ADMINISTRADOR')")
@RequiredArgsConstructor
public class AdminPrioridadController {

    private final AdminPrioridadService prioridadService;

    @GetMapping
    @Operation(
            summary = "Listar prioridades (administración)",
            description = "Solo **ADMINISTRADOR**. Devuelve todas las prioridades (activas e inactivas), "
                    + "ordenadas por nivel/orden, junto con su SLA y conteo de solicitudes asociadas.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado completo de prioridades."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden")
    })
    public List<PrioridadAdminResponse> listar() {
        return prioridadService.listar();
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Obtener detalle de una prioridad",
            description = "Solo **ADMINISTRADOR**. Devuelve los datos de SLA, estado y conteo de solicitudes de una prioridad.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Detalle de la prioridad."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    })
    public PrioridadAdminResponse obtener(
            @Parameter(description = "Identificador de la prioridad.", example = "1")
            @PathVariable Long id) {
        return prioridadService.obtener(id);
    }

    @PostMapping
    @Operation(
            summary = "Crear una prioridad con SLA",
            description = "Solo **ADMINISTRADOR**. Registra una nueva prioridad con nombre único "
                    + "(insensible a mayúsculas/minúsculas) y plazo SLA entre 1 y 365 días.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Prioridad creada; incluye cabecera Location."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public ResponseEntity<PrioridadAdminResponse> crear(@Valid @RequestBody GuardarPrioridadRequest request) {
        PrioridadAdminResponse creada = prioridadService.crear(request);
        return ResponseEntity.created(URI.create("/api/admin/prioridades/" + creada.id())).body(creada);
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Actualizar una prioridad y su SLA",
            description = "Solo **ADMINISTRADOR**. Actualiza nombre, plazo SLA, tipo de días, orden y estado activo. "
                    + "Los cambios de SLA solo aplican a nuevas solicitudes; impide dejar el sistema sin prioridades activas.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Prioridad actualizada."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public PrioridadAdminResponse actualizar(
            @Parameter(description = "Identificador de la prioridad.", example = "1")
            @PathVariable Long id,
            @Valid @RequestBody GuardarPrioridadRequest request) {
        return prioridadService.actualizar(id, request);
    }

    @PatchMapping("/{id}/estado")
    @Operation(
            summary = "Activar o desactivar una prioridad",
            description = "Solo **ADMINISTRADOR**. Cambia el estado lógico `activo` de la prioridad. "
                    + "Responde 409 Conflict si se intenta desactivar la última prioridad activa del sistema.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estado de la prioridad actualizado."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public PrioridadAdminResponse cambiarEstado(
            @Parameter(description = "Identificador de la prioridad.", example = "1")
            @PathVariable Long id,
            @Valid @RequestBody CambiarEstadoPrioridadRequest request) {
        return prioridadService.cambiarEstado(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Eliminar una prioridad",
            description = "Solo **ADMINISTRADOR**. Elimina físicamente la prioridad solo si no tiene solicitudes asociadas "
                    + "y no es la última prioridad activa del sistema; en caso contrario responde 409 Conflict.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Prioridad eliminada."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "Identificador de la prioridad.", example = "5")
            @PathVariable Long id) {
        prioridadService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
