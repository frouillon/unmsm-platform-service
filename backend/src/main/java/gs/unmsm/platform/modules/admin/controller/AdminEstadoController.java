package gs.unmsm.platform.modules.admin.controller;

import gs.unmsm.platform.modules.admin.dto.CambiarEstadoCatalogoRequest;
import gs.unmsm.platform.modules.admin.dto.EstadoAdminResponse;
import gs.unmsm.platform.modules.admin.dto.GuardarEstadoRequest;
import gs.unmsm.platform.modules.admin.service.AdminEstadoService;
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
@RequestMapping("/api/admin/estados")
@Tag(name = "Administración · Catálogos",
        description = "Gestión administrativa de áreas responsables, categorías, prioridades y estados.")
@PreAuthorize("hasRole('ADMINISTRADOR')")
@RequiredArgsConstructor
public class AdminEstadoController {

    private final AdminEstadoService estadoService;

    @GetMapping
    @Operation(
            summary = "Listar estados (administración)",
            description = "Solo **ADMINISTRADOR**. Devuelve todos los estados del catálogo (activos e inactivos), "
                    + "ordenados por orden de presentación, junto con sus conteos de solicitudes e historial.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado completo de estados."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden")
    })
    public List<EstadoAdminResponse> listar() {
        return estadoService.listar();
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Obtener detalle de un estado",
            description = "Solo **ADMINISTRADOR**. Devuelve los metadatos, banderas de protección y conteos de uso de un estado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Detalle del estado."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    })
    public EstadoAdminResponse obtener(
            @Parameter(description = "Identificador del estado.", example = "1")
            @PathVariable Long id) {
        return estadoService.obtener(id);
    }

    @PostMapping
    @Operation(
            summary = "Crear un estado personalizado",
            description = "Solo **ADMINISTRADOR**. Registra un nuevo estado personalizado (`esSistema = false`) "
                    + "con código único en `UPPER_SNAKE_CASE` y nombre único (insensibles a mayúsculas).")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Estado creado; incluye cabecera Location."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public ResponseEntity<EstadoAdminResponse> crear(@Valid @RequestBody GuardarEstadoRequest request) {
        EstadoAdminResponse creado = estadoService.crear(request);
        return ResponseEntity.created(URI.create("/api/admin/estados/" + creado.id())).body(creado);
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Actualizar un estado",
            description = "Solo **ADMINISTRADOR**. En los 6 estados base del ciclo de vida (`esSistema = true`) "
                    + "solo permite modificar la descripción y responde 409 Conflict ante cambios en atributos protegidos; "
                    + "en estados personalizados permite editar todos sus campos.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estado actualizado."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public EstadoAdminResponse actualizar(
            @Parameter(description = "Identificador del estado.", example = "1")
            @PathVariable Long id,
            @Valid @RequestBody GuardarEstadoRequest request) {
        return estadoService.actualizar(id, request);
    }

    @PatchMapping("/{id}/estado")
    @Operation(
            summary = "Activar o desactivar un estado personalizado",
            description = "Solo **ADMINISTRADOR**. Cambia la disponibilidad `activo` de un estado personalizado. "
                    + "Responde 409 Conflict si se intenta modificar un estado base del ciclo de vida (`esSistema = true`).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Disponibilidad del estado actualizada."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public EstadoAdminResponse cambiarEstado(
            @Parameter(description = "Identificador del estado.", example = "7")
            @PathVariable Long id,
            @Valid @RequestBody CambiarEstadoCatalogoRequest request) {
        return estadoService.cambiarEstado(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Eliminar un estado personalizado",
            description = "Solo **ADMINISTRADOR**. Elimina físicamente un estado personalizado solo si no es del sistema "
                    + "ni tiene solicitudes o movimientos de historial asociados; en caso contrario responde 409 Conflict.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Estado eliminado."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "Identificador del estado.", example = "7")
            @PathVariable Long id) {
        estadoService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
