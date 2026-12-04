package gs.unmsm.platform.modules.admin;

import com.jayway.jsonpath.JsonPath;
import gs.unmsm.platform.common.security.JwtService;
import gs.unmsm.platform.common.security.UsuarioAutenticado;
import gs.unmsm.platform.modules.usuario.model.Area;
import gs.unmsm.platform.modules.usuario.model.Usuario;
import gs.unmsm.platform.modules.usuario.repository.AreaRepository;
import gs.unmsm.platform.modules.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.storage.evidencias-dir=target/test-evidencias")
@AutoConfigureMockMvc
@Transactional
class AdminAreaControllerTest {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;
    @Autowired UsuarioRepository usuarios;
    @Autowired AreaRepository areas;

    @Test
    void crudCompletoDeAreasParaAdministrador() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");

        // Crear área válida -> 201 Created + Location
        String respuestaCrear = mvc.perform(post("/api/admin/areas")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"  Bienestar estudiantil  ","descripcion":"Atención de comedor y tópico."}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/admin/areas/")))
                .andExpect(jsonPath("$.nombre").value("Bienestar estudiantil"))
                .andExpect(jsonPath("$.descripcion").value("Atención de comedor y tópico."))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.categoriasCount").value(0))
                .andReturn().getResponse().getContentAsString();

        Integer id = JsonPath.read(respuestaCrear, "$.id");

        // Detalle existente (200) e inexistente (404)
        mvc.perform(get("/api/admin/areas/{id}", id).header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Bienestar estudiantil"));
        mvc.perform(get("/api/admin/areas/999999").header("Authorization", admin))
                .andExpect(status().isNotFound());

        // Actualizar área existente (200) y no existente (404)
        mvc.perform(put("/api/admin/areas/{id}", id)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Bienestar universitario","descripcion":"Servicios médicos y alimentación."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Bienestar universitario"))
                .andExpect(jsonPath("$.descripcion").value("Servicios médicos y alimentación."))
                .andExpect(jsonPath("$.activo").value(true));

        mvc.perform(put("/api/admin/areas/999999")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Inexistente"}
                                """))
                .andExpect(status().isNotFound());

        // Desactivar y reactivar vía PATCH (200) + validación de null (400)
        mvc.perform(patch("/api/admin/areas/{id}/estado", id)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activo":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        // El listado administrativo incluye inactivas
        mvc.perform(get("/api/admin/areas").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(greaterThanOrEqualTo(6)))
                .andExpect(jsonPath("$[*].nombre").value(hasItem("Bienestar universitario")));

        mvc.perform(patch("/api/admin/areas/{id}/estado", id)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activo":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(true));

        mvc.perform(patch("/api/admin/areas/{id}/estado", id)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.activo").exists());

        // Eliminar área sin dependencias -> 204 No Content
        mvc.perform(delete("/api/admin/areas/{id}", id).header("Authorization", admin))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/admin/areas/{id}", id).header("Authorization", admin))
                .andExpect(status().isNotFound());
    }

    @Test
    void rechazaNombreVacioExcesivoODuplicadoCon400Y409() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");
        String nombreLargo = "A".repeat(101);

        mvc.perform(post("/api/admin/areas")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.nombre").exists());

        mvc.perform(post("/api/admin/areas")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"" + nombreLargo + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.nombre").exists());

        // Duplicado ignorando mayúsculas/minúsculas y espacios -> 409 Conflict
        mvc.perform(post("/api/admin/areas")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"  MANTENIMIENTO GENERAL "}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Ya existe")));

        // Colisión en PUT contra otra área existente -> 409 Conflict
        Area infra = areas.findByNombre("Infraestructura y obras").orElseThrow();
        mvc.perform(put("/api/admin/areas/{id}", infra.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"mantenimiento general"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void impideEliminarAreaConCategoriasOUsuariosAsociados() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");
        Area mantenimiento = areas.findByNombre("Mantenimiento general").orElseThrow();

        mvc.perform(delete("/api/admin/areas/{id}", mantenimiento.getId())
                        .header("Authorization", admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Desactívala")));
    }

    @Test
    void restringeTodosLosEndpointsDeAdminAreasSoloAAdministrador() throws Exception {
        Area existente = areas.findByNombre("Mantenimiento general").orElseThrow();

        // Sin token -> 401 Unauthorized
        mvc.perform(get("/api/admin/areas")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/admin/areas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Sin token"}
                                """))
                .andExpect(status().isUnauthorized());

        // ESTUDIANTE, TECNICO y SUPERVISOR -> 403 Forbidden en todos los métodos
        String[] noAdmins = {
                tokenDe("andrea.mendoza@unmsm.edu.pe"),
                tokenDe("carlos.quispe@unmsm.edu.pe"),
                tokenDe("ronald.munayco@unmsm.edu.pe")
        };

        for (String token : noAdmins) {
            mvc.perform(get("/api/admin/areas").header("Authorization", token))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/areas/{id}", existente.getId()).header("Authorization", token))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/api/admin/areas")
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"nombre":"No permitido"}
                                    """))
                    .andExpect(status().isForbidden());
            mvc.perform(put("/api/admin/areas/{id}", existente.getId())
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"nombre":"No permitido"}
                                    """))
                    .andExpect(status().isForbidden());
            mvc.perform(patch("/api/admin/areas/{id}/estado", existente.getId())
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"activo":false}
                                    """))
                    .andExpect(status().isForbidden());
            mvc.perform(delete("/api/admin/areas/{id}", existente.getId()).header("Authorization", token))
                    .andExpect(status().isForbidden());
        }
    }

    private String tokenDe(String correo) {
        Usuario u = usuarios.findByCorreoInstitucional(correo).orElseThrow();
        Long areaId = u.getArea() == null ? null : u.getArea().getId();
        return "Bearer " + jwtService.emitir(
                new UsuarioAutenticado(u.getId(), u.getNombres(), u.getRol().getNombre(), areaId)).token();
    }
}
