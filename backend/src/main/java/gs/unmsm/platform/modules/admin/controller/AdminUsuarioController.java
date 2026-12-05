package gs.unmsm.platform.modules.admin.controller;

import gs.unmsm.platform.common.security.UsuarioAutenticado;
import gs.unmsm.platform.modules.admin.dto.CambiarEstadoUsuarioRequest;
import gs.unmsm.platform.modules.admin.dto.GuardarUsuarioRequest;
import gs.unmsm.platform.modules.admin.dto.UsuarioAdminResponse;
import gs.unmsm.platform.modules.admin.service.AdminUsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
@RequestMapping("/api/admin/usuarios")
@Tag(name = "Administración · Usuarios y Roles", description = "Gestión administrativa de cuentas de usuario y roles.")
@PreAuthorize("hasRole('ADMINISTRADOR')")
@RequiredArgsConstructor
public class AdminUsuarioController {

    private final AdminUsuarioService usuarioService;

    @GetMapping
    @Operation(summary = "Listar usuarios (administración)",
            description = "Solo **ADMINISTRADOR**. Permite filtrar opcionalmente por rol, área y estado activo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado de usuarios."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden")
    })
    public List<UsuarioAdminResponse> listar(
            @RequestParam(required = false) Long rolId,
            @RequestParam(required = false) Long areaId,
            @RequestParam(required = false) Boolean activo) {
        return usuarioService.listar(rolId, areaId, activo);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener detalle de un usuario")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Detalle del usuario."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    })
    public UsuarioAdminResponse obtener(
            @Parameter(description = "Identificador del usuario.", example = "1")
            @PathVariable Long id) {
        return usuarioService.obtener(id);
    }

    @PostMapping
    @Operation(summary = "Crear un usuario",
            description = "Solo **ADMINISTRADOR**. Registra una cuenta institucional con rol y área según corresponda.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Usuario creado; incluye cabecera Location."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public ResponseEntity<UsuarioAdminResponse> crear(@Valid @RequestBody GuardarUsuarioRequest request) {
        UsuarioAdminResponse creado = usuarioService.crear(request);
        return ResponseEntity.created(URI.create("/api/admin/usuarios/" + creado.id())).body(creado);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar un usuario",
            description = "Solo **ADMINISTRADOR**. Actualiza datos, rol, área y opcionalmente la contraseña.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Usuario actualizado."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public UsuarioAdminResponse actualizar(
            @PathVariable Long id,
            @Valid @RequestBody GuardarUsuarioRequest request,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        return usuarioService.actualizar(id, request, actor);
    }

    @PatchMapping("/{id}/estado")
    @Operation(summary = "Activar o desactivar un usuario")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Estado actualizado."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound"),
            @ApiResponse(responseCode = "409", ref = "#/components/responses/Conflict")
    })
    public UsuarioAdminResponse cambiarEstado(
            @PathVariable Long id,
            @Valid @RequestBody CambiarEstadoUsuarioRequest request,
            @AuthenticationPrincipal UsuarioAutenticado actor) {
        return usuarioService.cambiarEstado(id, request, actor);
    }
}