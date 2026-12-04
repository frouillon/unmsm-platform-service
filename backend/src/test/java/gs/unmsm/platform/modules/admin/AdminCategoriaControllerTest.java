package gs.unmsm.platform.modules.admin;

import com.jayway.jsonpath.JsonPath;
import gs.unmsm.platform.common.security.JwtService;
import gs.unmsm.platform.common.security.UsuarioAutenticado;
import gs.unmsm.platform.modules.solicitud.model.Categoria;
import gs.unmsm.platform.modules.solicitud.repository.CategoriaRepository;
import gs.unmsm.platform.modules.solicitud.repository.PrioridadRepository;
import gs.unmsm.platform.modules.usuario.model.Area;
import gs.unmsm.platform.modules.usuario.model.Usuario;
import gs.unmsm.platform.modules.usuario.repository.AreaRepository;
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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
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
class AdminCategoriaControllerTest {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;
    @Autowired UsuarioRepository usuarios;
    @Autowired AreaRepository areas;
    @Autowired CategoriaRepository categorias;
    @Autowired PrioridadRepository prioridades;

    @Test
    void crudCompletoDeCategoriasYFiltrosParaAdministrador() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");
        Area ti = areas.findByNombre("Tecnologías de la información").orElseThrow();
        Area mantenimiento = areas.findByNombre("Mantenimiento general").orElseThrow();

        // Crear categoría válida -> 201 Created + Location
        String respuestaCrear = mvc.perform(post("/api/admin/categorias")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"  Conectividad y redes  ","descripcion":"Soporte de Wi-Fi y cableado.","areaId":%d,"requiereUbicacion":true}
                                """.formatted(ti.getId())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/admin/categorias/")))
                .andExpect(jsonPath("$.nombre").value("Conectividad y redes"))
                .andExpect(jsonPath("$.descripcion").value("Soporte de Wi-Fi y cableado."))
                .andExpect(jsonPath("$.areaId").value(ti.getId()))
                .andExpect(jsonPath("$.areaNombre").value("Tecnologías de la información"))
                .andExpect(jsonPath("$.areaActiva").value(true))
                .andExpect(jsonPath("$.requiereUbicacion").value(true))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.solicitudesCount").value(0))
                .andReturn().getResponse().getContentAsString();

        Integer id = JsonPath.read(respuestaCrear, "$.id");

        // Detalle existente (200) e inexistente (404)
        mvc.perform(get("/api/admin/categorias/{id}", id).header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Conectividad y redes"));
        mvc.perform(get("/api/admin/categorias/999999").header("Authorization", admin))
                .andExpect(status().isNotFound());

        // Actualizar categoría (200) y no existente (404)
        mvc.perform(put("/api/admin/categorias/{id}", id)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Cableado estructurado","descripcion":"Puntos de red en pabellones.","areaId":%d,"requiereUbicacion":false,"activo":true}
                                """.formatted(mantenimiento.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Cableado estructurado"))
                .andExpect(jsonPath("$.areaId").value(mantenimiento.getId()))
                .andExpect(jsonPath("$.areaNombre").value("Mantenimiento general"))
                .andExpect(jsonPath("$.requiereUbicacion").value(false))
                .andExpect(jsonPath("$.activo").value(true));

        mvc.perform(put("/api/admin/categorias/999999")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Inexistente","areaId":%d}
                                """.formatted(ti.getId())))
                .andExpect(status().isNotFound());

        // Desactivar vía PATCH y verificar filtros ?areaId y ?activo
        mvc.perform(patch("/api/admin/categorias/{id}/estado", id)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activo":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        mvc.perform(get("/api/admin/categorias")
                        .param("areaId", mantenimiento.getId().toString())
                        .param("activo", "false")
                        .header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre").value(hasItem("Cableado estructurado")))
                .andExpect(jsonPath("$[*].activo").value(everyItem(is(false))))
                .andExpect(jsonPath("$[*].areaId").value(everyItem(is(mantenimiento.getId().intValue()))));

        mvc.perform(get("/api/admin/categorias")
                        .param("activo", "true")
                        .header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre").value(not(hasItem("Cableado estructurado"))));

        // PATCH inválido sin activo -> 400
        mvc.perform(patch("/api/admin/categorias/{id}/estado", id)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.activo").exists());

        // Eliminar sin solicitudes asociadas -> 204 No Content
        mvc.perform(delete("/api/admin/categorias/{id}", id).header("Authorization", admin))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/admin/categorias/{id}", id).header("Authorization", admin))
                .andExpect(status().isNotFound());
    }

    @Test
    void rechazaCamposInvalidosNombreDuplicadoYAreaInexistenteOInactiva() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");
        Area ti = areas.findByNombre("Tecnologías de la información").orElseThrow();
        Area areaInactiva = areas.saveAndFlush(Area.builder().nombre("Área suspendida").activo(false).build());
        Categoria soporte = categorias.findByNombre("Soporte informático").orElseThrow();

        // Nombre vacío y sin área -> 400 con fieldErrors
        mvc.perform(post("/api/admin/categorias")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"   ","areaId":null}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.nombre").exists())
                .andExpect(jsonPath("$.fieldErrors.areaId").exists());

        // Nombre > 100 caracteres -> 400
        mvc.perform(post("/api/admin/categorias")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"" + "C".repeat(101) + "\",\"areaId\":" + ti.getId() + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.nombre").exists());

        // Nombre duplicado (case-insensitive y con espacios) -> 409
        mvc.perform(post("/api/admin/categorias")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"  SOPORTE INFORMÁTICO ","areaId":%d}
                                """.formatted(ti.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Ya existe")));

        // Colisión en PUT contra otra categoría -> 409
        Categoria mantenimiento = categorias.findByNombre("Mantenimiento").orElseThrow();
        mvc.perform(put("/api/admin/categorias/{id}", mantenimiento.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"soporte informático","areaId":%d}
                                """.formatted(ti.getId())))
                .andExpect(status().isConflict());

        // Área inexistente -> 404 (POST y PUT)
        mvc.perform(post("/api/admin/categorias")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Sin área","areaId":999999}
                                """))
                .andExpect(status().isNotFound());

        mvc.perform(put("/api/admin/categorias/{id}", soporte.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Soporte informático","areaId":999999}
                                """))
                .andExpect(status().isNotFound());

        // Área inactiva -> 400 con fieldErrors.areaId (POST y PUT)
        mvc.perform(post("/api/admin/categorias")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Sobre área inactiva","areaId":%d}
                                """.formatted(areaInactiva.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.areaId", containsString("inactiva")));

        mvc.perform(put("/api/admin/categorias/{id}", soporte.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Soporte informático","areaId":%d}
                                """.formatted(areaInactiva.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.areaId", containsString("inactiva")));
    }

    @Test
    void impideEliminarCategoriaConSolicitudesAsociadas() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");
        String estudiante = tokenDe("andrea.mendoza@unmsm.edu.pe");
        Categoria soporte = categorias.findByNombre("Soporte informático").orElseThrow();
        long prioridadId = prioridades.findByNombre("Media").orElseThrow().getId();

        String cuerpo = """
                {"categoriaId":%d,"prioridadId":%d,"asunto":"Falla de red","descripcion":"No hay conexión en el laboratorio 202 desde temprano."}
                """.formatted(soporte.getId(), prioridadId);
        mvc.perform(multipart("/api/solicitudes")
                        .file(new MockMultipartFile("solicitud", "", "application/json", cuerpo.getBytes(StandardCharsets.UTF_8)))
                        .header("Authorization", estudiante))
                .andExpect(status().isCreated());

        mvc.perform(delete("/api/admin/categorias/{id}", soporte.getId())
                        .header("Authorization", admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Desactívala")));
    }

    @Test
    void compatibilidadCatalogoPublicoYValidacionDeAreaInactivaYUbicacionEnSolicitudes() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");
        String estudiante = tokenDe("andrea.mendoza@unmsm.edu.pe");
        Categoria soporte = categorias.findByNombre("Soporte informático").orElseThrow();
        Categoria mantenimiento = categorias.findByNombre("Mantenimiento").orElseThrow();
        long prioridadId = prioridades.findByNombre("Media").orElseThrow().getId();

        // 1. Desactivar categoría -> desaparece de GET /api/catalogos/categorias y POST /api/solicitudes la rechaza
        mvc.perform(patch("/api/admin/categorias/{id}/estado", soporte.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":false}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/catalogos/categorias").header("Authorization", estudiante))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre").value(not(hasItem("Soporte informático"))));

        String reqCatInactiva = """
                {"categoriaId":%d,"prioridadId":%d,"asunto":"Equipo dañado","descripcion":"La computadora no arranca desde el primer turno de clase."}
                """.formatted(soporte.getId(), prioridadId);
        mvc.perform(multipart("/api/solicitudes")
                        .file(new MockMultipartFile("solicitud", "", "application/json", reqCatInactiva.getBytes(StandardCharsets.UTF_8)))
                        .header("Authorization", estudiante))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.categoriaId").exists());

        // 2. Desactivar el área de una categoría activa -> también desaparece del catálogo y se rechaza al registrar
        Area areaMant = mantenimiento.getArea();
        mvc.perform(patch("/api/admin/areas/{id}/estado", areaMant.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":false}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/catalogos/categorias").header("Authorization", estudiante))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre").value(not(hasItem("Mantenimiento"))));

        String reqAreaInactiva = """
                {"categoriaId":%d,"prioridadId":%d,"asunto":"Luminaria rota","descripcion":"El pasillo del segundo piso quedó sin luz desde ayer."}
                """.formatted(mantenimiento.getId(), prioridadId);
        mvc.perform(multipart("/api/solicitudes")
                        .file(new MockMultipartFile("solicitud", "", "application/json", reqAreaInactiva.getBytes(StandardCharsets.UTF_8)))
                        .header("Authorization", estudiante))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.categoriaId").exists());

        // 3. Reactivar área y exigir ubicación en Mantenimiento -> valida pabellón, nivel y ambiente
        mvc.perform(patch("/api/admin/areas/{id}/estado", areaMant.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":true}"))
                .andExpect(status().isOk());

        mvc.perform(put("/api/admin/categorias/{id}", mantenimiento.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Mantenimiento","areaId":%d,"requiereUbicacion":true,"activo":true}
                                """.formatted(areaMant.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiereUbicacion").value(true));

        mvc.perform(get("/api/catalogos/categorias").header("Authorization", estudiante))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombre == 'Mantenimiento')].requiereUbicacion").value(hasItem(true)));

        // Sin ubicación -> 400 con errores en pabellon, nivel y ambiente
        mvc.perform(multipart("/api/solicitudes")
                        .file(new MockMultipartFile("solicitud", "", "application/json", reqAreaInactiva.getBytes(StandardCharsets.UTF_8)))
                        .header("Authorization", estudiante))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.pabellon").exists())
                .andExpect(jsonPath("$.fieldErrors.nivel").exists())
                .andExpect(jsonPath("$.fieldErrors.ambiente").exists());

        // Con ubicación completa -> 201 Created
        String reqConUbicacion = """
                {"categoriaId":%d,"prioridadId":%d,"asunto":"Luminaria rota","descripcion":"El pasillo del segundo piso quedó sin luz desde ayer.",
                 "pabellon":"Pabellón A","nivel":"2.º piso","ambiente":"Pasillo norte"}
                """.formatted(mantenimiento.getId(), prioridadId);
        mvc.perform(multipart("/api/solicitudes")
                        .file(new MockMultipartFile("solicitud", "", "application/json", reqConUbicacion.getBytes(StandardCharsets.UTF_8)))
                        .header("Authorization", estudiante))
                .andExpect(status().isCreated());
    }

    @Test
    void restringeTodosLosEndpointsDeAdminCategoriasSoloAAdministrador() throws Exception {
        Categoria existente = categorias.findByNombre("Soporte informático").orElseThrow();
        Long areaId = existente.getArea().getId();

        // Sin token -> 401 Unauthorized
        mvc.perform(get("/api/admin/categorias")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/admin/categorias")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Sin token","areaId":%d}
                                """.formatted(areaId)))
                .andExpect(status().isUnauthorized());

        // ESTUDIANTE, TECNICO y SUPERVISOR -> 403 Forbidden en todos los métodos
        String[] noAdmins = {
                tokenDe("andrea.mendoza@unmsm.edu.pe"),
                tokenDe("carlos.quispe@unmsm.edu.pe"),
                tokenDe("ronald.munayco@unmsm.edu.pe")
        };

        for (String token : noAdmins) {
            mvc.perform(get("/api/admin/categorias").header("Authorization", token))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/categorias/{id}", existente.getId()).header("Authorization", token))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/api/admin/categorias")
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"nombre":"No permitido","areaId":%d}
                                    """.formatted(areaId)))
                    .andExpect(status().isForbidden());
            mvc.perform(put("/api/admin/categorias/{id}", existente.getId())
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"nombre":"No permitido","areaId":%d}
                                    """.formatted(areaId)))
                    .andExpect(status().isForbidden());
            mvc.perform(patch("/api/admin/categorias/{id}/estado", existente.getId())
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"activo\":false}"))
                    .andExpect(status().isForbidden());
            mvc.perform(delete("/api/admin/categorias/{id}", existente.getId()).header("Authorization", token))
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
