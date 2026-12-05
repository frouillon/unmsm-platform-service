package gs.unmsm.platform.modules.admin.controller;

import gs.unmsm.platform.modules.admin.dto.ActualizarConfiguracionRequest;
import gs.unmsm.platform.modules.admin.dto.ConfiguracionSistemaResponse;
import gs.unmsm.platform.modules.admin.service.AdminConfiguracionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/configuracion")
@Tag(name = "Administración · Configuración", description = "Parámetros globales de SLA, alertas y correo electrónico.")
@PreAuthorize("hasRole('ADMINISTRADOR')")
@RequiredArgsConstructor
public class AdminConfiguracionController {

    private final AdminConfiguracionService configuracionService;

    @GetMapping
    @Operation(summary = "Obtener configuración del sistema",
            description = "Solo **ADMINISTRADOR**. Devuelve los parámetros actuales de SLA, alertas y correo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Configuración actual."),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden")
    })
    public ConfiguracionSistemaResponse obtener() {
        return configuracionService.obtener();
    }

    @PutMapping
    @Operation(summary = "Actualizar configuración del sistema",
            description = "Solo **ADMINISTRADOR**. Guarda los nuevos valores de SLA, alertas y correo en base de datos.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Configuración actualizada."),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest"),
            @ApiResponse(responseCode = "401", ref = "#/components/responses/Unauthorized"),
            @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden")
    })
    public ConfiguracionSistemaResponse actualizar(@Valid @RequestBody ActualizarConfiguracionRequest request) {
        return configuracionService.actualizar(request);
    }
}