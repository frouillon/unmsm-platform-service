package gs.unmsm.platform.modules.admin;

import com.jayway.jsonpath.JsonPath;
import gs.unmsm.platform.common.security.JwtService;
import gs.unmsm.platform.common.security.UsuarioAutenticado;
import gs.unmsm.platform.modules.solicitud.model.Prioridad;
import gs.unmsm.platform.modules.solicitud.model.Solicitud;
import gs.unmsm.platform.modules.solicitud.repository.CategoriaRepository;
import gs.unmsm.platform.modules.solicitud.repository.PrioridadRepository;
import gs.unmsm.platform.modules.solicitud.repository.SolicitudRepository;
import gs.unmsm.platform.modules.solicitud.service.SlaCalculator;
import gs.unmsm.platform.modules.usuario.model.Usuario;
import gs.unmsm.platform.modules.usuario.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.storage.evidencias-dir=target/test-evidencias")
@AutoConfigureMockMvc
@Transactional
class AdminPrioridadControllerTest {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;
    @Autowired UsuarioRepository usuarios;
    @Autowired CategoriaRepository categorias;
    @Autowired PrioridadRepository prioridades;
    @Autowired SolicitudRepository solicitudes;

    @Test
    void crudCompletoDePrioridadesParaAdministrador() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");

        // Listado inicial ordenado Urgente -> Baja
        mvc.perform(get("/api/admin/prioridades").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre").value(contains("Urgente", "Alta", "Media", "Baja")));

        // Crear prioridad válida sin orden explícito -> 201 Created + Location + orden automático 5
        String respuestaCrear = mvc.perform(post("/api/admin/prioridades")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"  Crítica  ","slaDias":2,"diasHabiles":false}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/admin/prioridades/")))
                .andExpect(jsonPath("$.nombre").value("Crítica"))
                .andExpect(jsonPath("$.slaDias").value(2))
                .andExpect(jsonPath("$.diasHabiles").value(false))
                .andExpect(jsonPath("$.orden").value(5))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.solicitudesCount").value(0))
                .andReturn().getResponse().getContentAsString();

        Integer id = JsonPath.read(respuestaCrear, "$.id");

        // Detalle existente (200) e inexistente (404)
        mvc.perform(get("/api/admin/prioridades/{id}", id).header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Crítica"));
        mvc.perform(get("/api/admin/prioridades/999999").header("Authorization", admin))
                .andExpect(status().isNotFound());

        // Actualizar prioridad (200) e inexistente (404)
        mvc.perform(put("/api/admin/prioridades/{id}", id)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Emergencia","slaDias":1,"diasHabiles":true,"orden":1,"activo":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Emergencia"))
                .andExpect(jsonPath("$.slaDias").value(1))
                .andExpect(jsonPath("$.diasHabiles").value(true))
                .andExpect(jsonPath("$.orden").value(1))
                .andExpect(jsonPath("$.activo").value(true));

        mvc.perform(put("/api/admin/prioridades/999999")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Inexistente","slaDias":5,"diasHabiles":true}
                                """))
                .andExpect(status().isNotFound());

        // PATCH inválido sin activo -> 400
        mvc.perform(patch("/api/admin/prioridades/{id}/estado", id)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.activo").exists());

        // Desactivar vía PATCH -> 200
        mvc.perform(patch("/api/admin/prioridades/{id}/estado", id)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        // Eliminar sin solicitudes asociadas -> 204 No Content
        mvc.perform(delete("/api/admin/prioridades/{id}", id).header("Authorization", admin))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/admin/prioridades/{id}", id).header("Authorization", admin))
                .andExpect(status().isNotFound());
    }

    @Test
    void rechazaLimitesDeSlaNombreDuplicadoYCamposInvalidos() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");
        Prioridad media = prioridades.findByNombre("Media").orElseThrow();

        // slaDias = 0, -1 y 366 -> 400 Bad Request
        for (int invalido : new int[]{0, -1, 366}) {
            mvc.perform(post("/api/admin/prioridades")
                            .header("Authorization", admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"nombre":"Prueba SLA","slaDias":%d,"diasHabiles":true}
                                    """.formatted(invalido)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.slaDias").exists());
        }

        // Límites válidos: slaDias = 1 y 365 -> 201 Created
        mvc.perform(post("/api/admin/prioridades")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Mínimo válido","slaDias":1,"diasHabiles":true,"orden":1}
                                """))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/admin/prioridades")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Máximo válido","slaDias":365,"diasHabiles":false,"orden":999}
                                """))
                .andExpect(status().isCreated());

        // Nombre vacío, >50 caracteres, diasHabiles nulo y orden fuera de rango -> 400
        mvc.perform(post("/api/admin/prioridades")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"   ","slaDias":null,"diasHabiles":null,"orden":0}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.nombre").exists())
                .andExpect(jsonPath("$.fieldErrors.slaDias").exists())
                .andExpect(jsonPath("$.fieldErrors.diasHabiles").exists())
                .andExpect(jsonPath("$.fieldErrors.orden").exists());

        mvc.perform(post("/api/admin/prioridades")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"" + "P".repeat(51) + "\",\"slaDias\":5,\"diasHabiles\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.nombre").exists());

        // Nombre duplicado case-insensitive con espacios en POST y PUT -> 409 Conflict
        mvc.perform(post("/api/admin/prioridades")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"  URGENTE  ","slaDias":1,"diasHabiles":false}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Ya existe")));

        mvc.perform(put("/api/admin/prioridades/{id}", media.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"alta","slaDias":3,"diasHabiles":true}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void impideDesactivarOEliminarUltimaPrioridadActivaYBloqueaBorradoConSolicitudes() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");
        String estudiante = tokenDe("andrea.mendoza@unmsm.edu.pe");
        Prioridad urgente = prioridades.findByNombre("Urgente").orElseThrow();
        Prioridad alta = prioridades.findByNombre("Alta").orElseThrow();
        Prioridad media = prioridades.findByNombre("Media").orElseThrow();
        Prioridad baja = prioridades.findByNombre("Baja").orElseThrow();

        // Asociar una solicitud a Media y confirmar que DELETE responde 409
        long categoriaId = categorias.findByNombre("Soporte informático").orElseThrow().getId();
        registrarSolicitud(estudiante, categoriaId, media.getId(), "Falla en equipo de cómputo");

        mvc.perform(delete("/api/admin/prioridades/{id}", media.getId()).header("Authorization", admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Desactívala")));

        // Desactivar Alta, Media y Baja dejando solo Urgente activa
        for (Prioridad p : new Prioridad[]{alta, media, baja}) {
            mvc.perform(patch("/api/admin/prioridades/{id}/estado", p.getId())
                            .header("Authorization", admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"activo\":false}"))
                    .andExpect(status().isOk());
        }

        // Intentar desactivar vía PATCH, desactivar vía PUT o eliminar Urgente (última activa) -> 409
        mvc.perform(patch("/api/admin/prioridades/{id}/estado", urgente.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":false}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("última prioridad activa")));

        mvc.perform(put("/api/admin/prioridades/{id}", urgente.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Urgente","slaDias":1,"diasHabiles":false,"orden":1,"activo":false}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("última prioridad activa")));

        mvc.perform(delete("/api/admin/prioridades/{id}", urgente.getId()).header("Authorization", admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("última prioridad activa")));

        // Pero una prioridad ya inactiva sin solicitudes (Baja) SÍ puede eliminarse aunque solo quede Urgente activa
        mvc.perform(delete("/api/admin/prioridades/{id}", baja.getId()).header("Authorization", admin))
                .andExpect(status().isNoContent());
    }

    @Test
    void cambioDeSlaSoloAfectaNuevasSolicitudesYCatalogoPublicoExcluyeInactivas() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");
        String estudiante = tokenDe("andrea.mendoza@unmsm.edu.pe");
        long categoriaId = categorias.findByNombre("Soporte informático").orElseThrow().getId();
        Prioridad media = prioridades.findByNombre("Media").orElseThrow();
        Prioridad baja = prioridades.findByNombre("Baja").orElseThrow();

        // 1. Registrar solicitud S1 con Media (7 días hábiles)
        String codigoS1 = registrarSolicitud(estudiante, categoriaId, media.getId(), "Solicitud antes del cambio SLA");
        Solicitud s1Antes = solicitudes.findByCodigo(codigoS1).orElseThrow();
        LocalDateTime vencimientoOriginalS1 = s1Antes.getFechaVencimiento();

        // 2. Modificar Media a 2 días calendario y orden 1
        mvc.perform(put("/api/admin/prioridades/{id}", media.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Media","slaDias":2,"diasHabiles":false,"orden":1,"activo":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slaDias").value(2))
                .andExpect(jsonPath("$.diasHabiles").value(false));

        // 3. Registrar solicitud S2 con Media actualizada
        String codigoS2 = registrarSolicitud(estudiante, categoriaId, media.getId(), "Solicitud después del cambio SLA");
        Solicitud s1Despues = solicitudes.findByCodigo(codigoS1).orElseThrow();
        Solicitud s2 = solicitudes.findByCodigo(codigoS2).orElseThrow();
        Prioridad mediaActualizada = prioridades.findById(media.getId()).orElseThrow();

        // S1 conserva su fechaVencimiento histórica; S2 refleja exactamente el nuevo SLA (2 días calendario)
        assertThat(s1Despues.getFechaVencimiento()).isEqualTo(vencimientoOriginalS1);
        assertThat(s2.getFechaVencimiento()).isEqualTo(SlaCalculator.vencimiento(s2.getFechaCreacion(), mediaActualizada));
        assertThat(s2.getFechaVencimiento()).isEqualTo(s2.getFechaCreacion().plusDays(2));

        // 4. Desactivar Baja -> desaparece de GET /api/catalogos/prioridades y POST /api/solicitudes la rechaza con 400
        mvc.perform(patch("/api/admin/prioridades/{id}/estado", baja.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":false}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/catalogos/prioridades").header("Authorization", estudiante))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre").value(not(hasItem("Baja"))))
                .andExpect(jsonPath("$[0].slaDias").exists())
                .andExpect(jsonPath("$[0].diasHabiles").exists())
                .andExpect(jsonPath("$[0].activo").doesNotExist());

        String reqInactiva = """
                {"categoriaId":%d,"prioridadId":%d,"asunto":"Con prioridad inactiva","descripcion":"Intento de registro con una prioridad previamente desactivada."}
                """.formatted(categoriaId, baja.getId());
        mvc.perform(multipart("/api/solicitudes")
                        .file(new MockMultipartFile("solicitud", "", "application/json", reqInactiva.getBytes(StandardCharsets.UTF_8)))
                        .header("Authorization", estudiante))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.prioridadId").exists());
    }

    @Test
    void restringeTodosLosEndpointsDeAdminPrioridadesSoloAAdministrador() throws Exception {
        Prioridad existente = prioridades.findByNombre("Media").orElseThrow();

        // Sin token -> 401 Unauthorized
        mvc.perform(get("/api/admin/prioridades")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/admin/prioridades")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Sin token","slaDias":3,"diasHabiles":true}
                                """))
                .andExpect(status().isUnauthorized());

        // ESTUDIANTE, TECNICO y SUPERVISOR -> 403 Forbidden en todos los métodos
        String[] noAdmins = {
                tokenDe("andrea.mendoza@unmsm.edu.pe"),
                tokenDe("carlos.quispe@unmsm.edu.pe"),
                tokenDe("ronald.munayco@unmsm.edu.pe")
        };

        for (String token : noAdmins) {
            mvc.perform(get("/api/admin/prioridades").header("Authorization", token))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/prioridades/{id}", existente.getId()).header("Authorization", token))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/api/admin/prioridades")
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"nombre":"No permitido","slaDias":3,"diasHabiles":true}
                                    """))
                    .andExpect(status().isForbidden());
            mvc.perform(put("/api/admin/prioridades/{id}", existente.getId())
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"nombre":"No permitido","slaDias":3,"diasHabiles":true}
                                    """))
                    .andExpect(status().isForbidden());
            mvc.perform(patch("/api/admin/prioridades/{id}/estado", existente.getId())
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"activo\":false}"))
                    .andExpect(status().isForbidden());
            mvc.perform(delete("/api/admin/prioridades/{id}", existente.getId()).header("Authorization", token))
                    .andExpect(status().isForbidden());
        }
    }

    private String registrarSolicitud(String token, long categoriaId, long prioridadId, String asunto) throws Exception {
        String cuerpo = """
                {"categoriaId":%d,"prioridadId":%d,"asunto":"%s","descripcion":"Descripción de prueba suficientemente larga para registrar la solicitud."}
                """.formatted(categoriaId, prioridadId, asunto);
        String resp = mvc.perform(multipart("/api/solicitudes")
                        .file(new MockMultipartFile("solicitud", "", "application/json", cuerpo.getBytes(StandardCharsets.UTF_8)))
                        .header("Authorization", token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resp, "$.codigo");
    }

    private String tokenDe(String correo) {
        Usuario u = usuarios.findByCorreoInstitucional(correo).orElseThrow();
        Long areaId = u.getArea() == null ? null : u.getArea().getId();
        return "Bearer " + jwtService.emitir(
                new UsuarioAutenticado(u.getId(), u.getNombres(), u.getRol().getNombre(), areaId)).token();
    }
}
