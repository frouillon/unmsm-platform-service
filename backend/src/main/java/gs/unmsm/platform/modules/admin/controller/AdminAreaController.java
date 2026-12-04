package gs.unmsm.platform.modules.admin.controller;

import gs.unmsm.platform.modules.admin.dto.AreaAdminResponse;
import gs.unmsm.platform.modules.admin.dto.CambiarEstadoAreaRequest;
import gs.unmsm.platform.modules.admin.dto.GuardarAreaRequest;
import gs.unmsm.platform.modules.admin.service.AdminAreaService;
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
@RequestMapping("/api/admin/areas")
@Tag(name = "Administración · Catálogos",
        description = "Gestión administrativa de áreas responsables, categorías, prioridades y estados.")
@PreAuthorize("hasRole('ADMINISTRADOR')")
@RequiredArgsConstructor
public class AdminAreaController {

    private final AdminAreaService areaService;

    @GetMapping
    @Operation(
            summary = "Listar áreas responsables (administración)",
            description = "Solo **ADMINISTRADOR**. Devuelve todas las áreas (activas e inactivas), ordenadas alfabéticamente, "
                    + "junto con el conteo de categorías, usuarios y solicitudes asociadas.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado completo de áreas responsables."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden")
    })
    public List<AreaAdminResponse> listar() {
        return areaService.listar();
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Obtener detalle de un área responsable",
            description = "Solo **ADMINISTRADOR**. Devuelve los datos y conteos asociados de un área específica.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Detalle del área responsable."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    })
    public AreaAdminResponse obtener(
            @Parameter(description = "Identificador del área.", example = "1")
            @PathVariable Long id) {
        return areaService.obtener(id);
    }

    @PostMapping
    @Operation(
            summary = "Crear un área responsable",
            description = "Solo **ADMINISTRADOR**. Registra una nueva área responsable con nombre único "
                    + "(insensible a mayúsculas/minúsculas y espacios en los extremos).")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Área creada; incluye cabecera Location."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public ResponseEntity<AreaAdminResponse> crear(@Valid @RequestBody GuardarAreaRequest request) {
        AreaAdminResponse creada = areaService.crear(request);
        return ResponseEntity.created(URI.create("/api/admin/areas/" + creada.id())).body(creada);
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Actualizar un área responsable",
            description = "Solo **ADMINISTRADOR**. Actualiza nombre, descripción y opcionalmente el estado activo del área.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Área actualizada."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public AreaAdminResponse actualizar(
            @Parameter(description = "Identificador del área.", example = "1")
            @PathVariable Long id,
            @Valid @RequestBody GuardarAreaRequest request) {
        return areaService.actualizar(id, request);
    }

    @PatchMapping("/{id}/estado")
    @Operation(
            summary = "Activar o desactivar un área responsable",
            description = "Solo **ADMINISTRADOR**. Cambia el estado lógico `activo` del área sin eliminar su historial.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estado del área actualizado."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    })
    public AreaAdminResponse cambiarEstado(
            @Parameter(description = "Identificador del área.", example = "1")
            @PathVariable Long id,
            @Valid @RequestBody CambiarEstadoAreaRequest request) {
        return areaService.cambiarEstado(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Eliminar un área responsable",
            description = "Solo **ADMINISTRADOR**. Elimina físicamente el área solo si no tiene categorías, "
                    + "usuarios ni solicitudes asociadas; en caso contrario responde 409 Conflict recomendando desactivarla.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Área eliminada."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "Identificador del área.", example = "10")
            @PathVariable Long id) {
        areaService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
