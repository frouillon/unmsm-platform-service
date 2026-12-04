package gs.unmsm.platform.modules.admin.controller;

import gs.unmsm.platform.modules.admin.dto.CambiarEstadoCategoriaRequest;
import gs.unmsm.platform.modules.admin.dto.CategoriaAdminResponse;
import gs.unmsm.platform.modules.admin.dto.GuardarCategoriaRequest;
import gs.unmsm.platform.modules.admin.service.AdminCategoriaService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/admin/categorias")
@Tag(name = "Administración · Catálogos",
        description = "Gestión administrativa de áreas responsables, categorías, prioridades y estados.")
@PreAuthorize("hasRole('ADMINISTRADOR')")
@RequiredArgsConstructor
public class AdminCategoriaController {

    private final AdminCategoriaService categoriaService;

    @GetMapping
    @Operation(
            summary = "Listar categorías (administración)",
            description = "Solo **ADMINISTRADOR**. Devuelve todas las categorías (activas e inactivas), ordenadas "
                    + "alfabéticamente, con su área responsable, bandera de ubicación y conteo de solicitudes. "
                    + "Soporta filtros opcionales por `areaId` y `activo`.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado de categorías."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden")
    })
    public List<CategoriaAdminResponse> listar(
            @Parameter(description = "Filtra por identificador del área responsable.", example = "3")
            @RequestParam(required = false) Long areaId,
            @Parameter(description = "Filtra por estado activo (true/false).", example = "true")
            @RequestParam(required = false) Boolean activo) {
        return categoriaService.listar(areaId, activo);
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Obtener detalle de una categoría",
            description = "Solo **ADMINISTRADOR**. Devuelve los datos administrativos y conteo de solicitudes de una categoría.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Detalle de la categoría."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    })
    public CategoriaAdminResponse obtener(
            @Parameter(description = "Identificador de la categoría.", example = "3")
            @PathVariable Long id) {
        return categoriaService.obtener(id);
    }

    @PostMapping
    @Operation(
            summary = "Crear una categoría",
            description = "Solo **ADMINISTRADOR**. Registra una nueva categoría vinculada a un área responsable activa "
                    + "y con nombre único (insensible a mayúsculas/minúsculas y espacios en los extremos).")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Categoría creada; incluye cabecera Location."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public ResponseEntity<CategoriaAdminResponse> crear(@Valid @RequestBody GuardarCategoriaRequest request) {
        CategoriaAdminResponse creada = categoriaService.crear(request);
        return ResponseEntity.created(URI.create("/api/admin/categorias/" + creada.id())).body(creada);
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Actualizar una categoría",
            description = "Solo **ADMINISTRADOR**. Actualiza nombre, descripción, área responsable activa, "
                    + "exigencia de ubicación y estado activo de la categoría.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Categoría actualizada."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public CategoriaAdminResponse actualizar(
            @Parameter(description = "Identificador de la categoría.", example = "3")
            @PathVariable Long id,
            @Valid @RequestBody GuardarCategoriaRequest request) {
        return categoriaService.actualizar(id, request);
    }

    @PatchMapping("/{id}/estado")
    @Operation(
            summary = "Activar o desactivar una categoría",
            description = "Solo **ADMINISTRADOR**. Cambia el estado lógico `activo` de la categoría sin afectar solicitudes previas.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estado de la categoría actualizado."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    })
    public CategoriaAdminResponse cambiarEstado(
            @Parameter(description = "Identificador de la categoría.", example = "3")
            @PathVariable Long id,
            @Valid @RequestBody CambiarEstadoCategoriaRequest request) {
        return categoriaService.cambiarEstado(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Eliminar una categoría",
            description = "Solo **ADMINISTRADOR**. Elimina físicamente la categoría solo si no tiene solicitudes asociadas; "
                    + "en caso contrario responde 409 Conflict recomendando desactivarla.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Categoría eliminada."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public ResponseEntity<Void> eliminar(
            @Parameter(description = "Identificador de la categoría.", example = "10")
            @PathVariable Long id) {
        categoriaService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
