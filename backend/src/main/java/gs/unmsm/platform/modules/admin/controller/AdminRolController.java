package gs.unmsm.platform.modules.admin.controller;

import gs.unmsm.platform.modules.admin.dto.RolAdminResponse;
import gs.unmsm.platform.modules.admin.service.AdminUsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/roles")
@Tag(name = "Administración · Usuarios y Roles", description = "Gestión administrativa de cuentas de usuario y roles.")
@PreAuthorize("hasRole('ADMINISTRADOR')")
@RequiredArgsConstructor
public class AdminRolController {

    private final AdminUsuarioService usuarioService;

    @GetMapping
    @Operation(summary = "Listar roles del sistema",
            description = "Solo **ADMINISTRADOR**. Devuelve los roles disponibles y cuántos usuarios tiene cada uno.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Listado de roles."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden")
    })
    public List<RolAdminResponse> listar() {
        return usuarioService.listarRoles();
    }
}