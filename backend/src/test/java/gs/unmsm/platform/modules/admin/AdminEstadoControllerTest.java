package gs.unmsm.platform.modules.admin;

import com.jayway.jsonpath.JsonPath;
import gs.unmsm.platform.common.security.JwtService;
import gs.unmsm.platform.common.security.UsuarioAutenticado;
import gs.unmsm.platform.modules.solicitud.model.Estado;
import gs.unmsm.platform.modules.solicitud.model.EstadoNombre;
import gs.unmsm.platform.modules.solicitud.model.Solicitud;
import gs.unmsm.platform.modules.solicitud.repository.CategoriaRepository;
import gs.unmsm.platform.modules.solicitud.repository.EstadoRepository;
import gs.unmsm.platform.modules.solicitud.repository.PrioridadRepository;
import gs.unmsm.platform.modules.solicitud.repository.SolicitudRepository;
import gs.unmsm.platform.modules.trazabilidad.model.HistorialEstado;
import gs.unmsm.platform.modules.trazabilidad.repository.HistorialEstadoRepository;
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
class AdminEstadoControllerTest {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;
    @Autowired UsuarioRepository usuarios;
    @Autowired CategoriaRepository categorias;
    @Autowired PrioridadRepository prioridades;
    @Autowired EstadoRepository estados;
    @Autowired SolicitudRepository solicitudes;
    @Autowired HistorialEstadoRepository historial;

    @Test
    void listaEstadosBaseOrdenadosYMantieneConsistenciaDeConteosConEstadoOrigenNulo() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");
        String estudiante = tokenDe("andrea.mendoza@unmsm.edu.pe");

        // Registrar una solicitud crea un registro en historial_estado con estado_origen_id = NULL y estado_destino = Pendiente
        registrarSolicitud(estudiante, "Falla en proyector de aula");

        String listadoJson = mvc.perform(get("/api/admin/estados").header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].nombre").value(contains(
                        EstadoNombre.PENDIENTE,
                        EstadoNombre.EN_REVISION,
                        EstadoNombre.ASIGNADO,
                        EstadoNombre.EN_PROCESO,
                        EstadoNombre.RESUELTO,
                        EstadoNombre.CERRADO)))
                .andExpect(jsonPath("$[*].orden").value(contains(1, 2, 3, 4, 5, 6)))
                .andExpect(jsonPath("$[0].codigo").value("PENDIENTE"))
                .andExpect(jsonPath("$[0].esSistema").value(true))
                .andExpect(jsonPath("$[0].esFinal").value(false))
                .andExpect(jsonPath("$[5].codigo").value("CERRADO"))
                .andExpect(jsonPath("$[5].esFinal").value(true))
                .andReturn().getResponse().getContentAsString();

        Integer pendienteId = JsonPath.read(listadoJson, "$[0].id");
        Number solicitudesListado = JsonPath.read(listadoJson, "$[0].solicitudesCount");
        Number historialListado = JsonPath.read(listadoJson, "$[0].historialCount");
        assertThat(solicitudesListado.longValue()).isGreaterThanOrEqualTo(1L);
        assertThat(historialListado.longValue()).isGreaterThanOrEqualTo(1L);

        // obtener(id) debe devolver exactamente los mismos conteos que listar() para Pendiente
        mvc.perform(get("/api/admin/estados/{id}", pendienteId).header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solicitudesCount").value(solicitudesListado.longValue()))
                .andExpect(jsonPath("$.historialCount").value(historialListado.longValue()));
    }

    @Test
    void crudCompletoSobreEstadoPersonalizado() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");

        // POST crear -> 201 Created + Location + normalización de código a UPPER_SNAKE_CASE y esSistema=false
        String respuestaCrear = mvc.perform(post("/api/admin/estados")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigo":"  en_espera_repuesto  ","nombre":"  En espera de repuesto  ","descripcion":"  Aguardando proveedor  "}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/admin/estados/")))
                .andExpect(jsonPath("$.codigo").value("EN_ESPERA_REPUESTO"))
                .andExpect(jsonPath("$.nombre").value("En espera de repuesto"))
                .andExpect(jsonPath("$.descripcion").value("Aguardando proveedor"))
                .andExpect(jsonPath("$.orden").value(7))
                .andExpect(jsonPath("$.esFinal").value(false))
                .andExpect(jsonPath("$.esSistema").value(false))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.solicitudesCount").value(0))
                .andExpect(jsonPath("$.historialCount").value(0))
                .andReturn().getResponse().getContentAsString();

        Integer id = JsonPath.read(respuestaCrear, "$.id");

        // GET /{id} -> 200
        mvc.perform(get("/api/admin/estados/{id}", id).header("Authorization", admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("EN_ESPERA_REPUESTO"));

        // PUT /{id} -> 200
        mvc.perform(put("/api/admin/estados/{id}", id)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigo":"ESPERA_EXTERNA","nombre":"Espera externa","descripcion":"Pendiente de compra","orden":10,"esFinal":true,"activo":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("ESPERA_EXTERNA"))
                .andExpect(jsonPath("$.nombre").value("Espera externa"))
                .andExpect(jsonPath("$.descripcion").value("Pendiente de compra"))
                .andExpect(jsonPath("$.orden").value(10))
                .andExpect(jsonPath("$.esFinal").value(true))
                .andExpect(jsonPath("$.esSistema").value(false));

        // PATCH /{id}/estado -> 200 (desactivar y reactivar)
        mvc.perform(patch("/api/admin/estados/{id}/estado", id)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));

        mvc.perform(patch("/api/admin/estados/{id}/estado", id)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(true));

        // DELETE /{id} -> 204 No Content
        mvc.perform(delete("/api/admin/estados/{id}", id).header("Authorization", admin))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/admin/estados/{id}", id).header("Authorization", admin))
                .andExpect(status().isNotFound());
    }

    @Test
    void validaCampos400NoEncontrado404YDuplicados409() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");

        // Código nulo, vacío y en blanco -> determinísticamente @NotBlank (no @Pattern)
        for (String valorCodigo : new String[]{"null", "\"\"", "\"   \""}) {
            mvc.perform(post("/api/admin/estados")
                            .header("Authorization", admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"codigo\":" + valorCodigo + ",\"nombre\":\"Estado válido\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.codigo").value("Escribe el código del estado."));
        }

        // Formato inválido de código, nombre vacío, descripción > 255, orden fuera de 1..999 -> 400
        mvc.perform(post("/api/admin/estados")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"EN-ESPERA\",\"nombre\":\"   \",\"descripcion\":\""
                                + "D".repeat(256) + "\",\"orden\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.codigo").exists())
                .andExpect(jsonPath("$.fieldErrors.nombre").exists())
                .andExpect(jsonPath("$.fieldErrors.descripcion").exists())
                .andExpect(jsonPath("$.fieldErrors.orden").exists());

        mvc.perform(post("/api/admin/estados")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"VALIDO\",\"nombre\":\"Válido\",\"orden\":1000}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.orden").exists());

        // PATCH sin campo activo -> 400
        Estado pendiente = estados.findByNombre(EstadoNombre.PENDIENTE).orElseThrow();
        mvc.perform(patch("/api/admin/estados/{id}/estado", pendiente.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.activo").exists());

        // 404 para ID inexistente
        mvc.perform(get("/api/admin/estados/999999").header("Authorization", admin))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/admin/estados/999999")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"INEXISTENTE\",\"nombre\":\"Inexistente\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/admin/estados/999999/estado")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":false}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/admin/estados/999999").header("Authorization", admin))
                .andExpect(status().isNotFound());

        // 409 por código o nombre duplicado (insensible a mayúsculas)
        mvc.perform(post("/api/admin/estados")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"pendiente\",\"nombre\":\"Nuevo nombre\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("PENDIENTE")));

        mvc.perform(post("/api/admin/estados")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"CODIGO_NUEVO\",\"nombre\":\"  PENDIENTE  \"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("PENDIENTE")));

        // 409 por código o nombre duplicado en PUT sobre estado personalizado
        String respExtra = mvc.perform(post("/api/admin/estados")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"EXTRA_PUT\",\"nombre\":\"Extra PUT\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Integer extraId = JsonPath.read(respExtra, "$.id");

        mvc.perform(put("/api/admin/estados/{id}", extraId)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"CERRADO\",\"nombre\":\"Extra PUT\"}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/admin/estados/{id}", extraId)
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"EXTRA_PUT\",\"nombre\":\"cerrado\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void protegeLosEstadosBaseDelSistemaContraModificacionesDesactivacionYEliminacion() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");
        Estado pendiente = estados.findByNombre(EstadoNombre.PENDIENTE).orElseThrow();

        // PUT manteniendo atributos protegidos sin cambios y editando solo descripción -> 200 OK
        mvc.perform(put("/api/admin/estados/{id}", pendiente.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigo":"PENDIENTE","nombre":"Pendiente","descripcion":"Descripción actualizada por admin.","orden":1,"esFinal":false,"activo":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descripcion").value("Descripción actualizada por admin."))
                .andExpect(jsonPath("$.esSistema").value(true));

        // PUT alterando código -> 409
        mvc.perform(put("/api/admin/estados/{id}", pendiente.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigo":"PENDIENTE_X","nombre":"Pendiente","descripcion":"Desc","orden":1,"esFinal":false,"activo":true}
                                """))
                .andExpect(status().isConflict());

        // PUT alterando nombre -> 409
        mvc.perform(put("/api/admin/estados/{id}", pendiente.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigo":"PENDIENTE","nombre":"Pendiente editado","descripcion":"Desc","orden":1,"esFinal":false,"activo":true}
                                """))
                .andExpect(status().isConflict());

        // PUT alterando orden -> 409
        mvc.perform(put("/api/admin/estados/{id}", pendiente.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigo":"PENDIENTE","nombre":"Pendiente","descripcion":"Desc","orden":2,"esFinal":false,"activo":true}
                                """))
                .andExpect(status().isConflict());

        // PUT alterando esFinal -> 409
        mvc.perform(put("/api/admin/estados/{id}", pendiente.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigo":"PENDIENTE","nombre":"Pendiente","descripcion":"Desc","orden":1,"esFinal":true,"activo":true}
                                """))
                .andExpect(status().isConflict());

        // PUT con activo = false -> 409
        mvc.perform(put("/api/admin/estados/{id}", pendiente.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigo":"PENDIENTE","nombre":"Pendiente","descripcion":"Desc","orden":1,"esFinal":false,"activo":false}
                                """))
                .andExpect(status().isConflict());

        // PATCH /{id}/estado con activo = false y activo = true -> 409 en ambos
        mvc.perform(patch("/api/admin/estados/{id}/estado", pendiente.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":false}"))
                .andExpect(status().isConflict());

        mvc.perform(patch("/api/admin/estados/{id}/estado", pendiente.getId())
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"activo\":true}"))
                .andExpect(status().isConflict());

        // DELETE /{id} -> 409
        mvc.perform(delete("/api/admin/estados/{id}", pendiente.getId())
                        .header("Authorization", admin))
                .andExpect(status().isConflict());
    }

    @Test
    void impideEliminarEstadosPersonalizadosReferenciadosEnSolicitudOEnHistorial() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");
        String estudiante = tokenDe("andrea.mendoza@unmsm.edu.pe");
        Usuario adminUsuario = usuarios.findByCorreoInstitucional("marcos.vidal@unmsm.edu.pe").orElseThrow();
        Estado pendiente = estados.findByNombre(EstadoNombre.PENDIENTE).orElseThrow();

        String codigoSolicitud = registrarSolicitud(estudiante, "Solicitud para probar integridad referencial");
        Solicitud solicitud = solicitudes.findByCodigo(codigoSolicitud).orElseThrow();

        // (a) Estado personalizado asignado en solicitud.estado -> DELETE 409
        Estado enSolicitud = estados.saveAndFlush(Estado.builder()
                .codigo("PERSONAL_SOL").nombre("Personal Solicitud").orden(7)
                .esFinal(false).esSistema(false).activo(true).build());
        solicitud.setEstado(enSolicitud);
        solicitudes.saveAndFlush(solicitud);

        mvc.perform(delete("/api/admin/estados/{id}", enSolicitud.getId()).header("Authorization", admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("1 solicitud")))
                .andExpect(jsonPath("$.message", containsString("Desactívalo")));

        // Restaurar solicitud.estado a Pendiente para probar referencias únicamente en historial_estado
        solicitud.setEstado(pendiente);
        solicitudes.saveAndFlush(solicitud);

        // (b1) Referenciado únicamente como estadoDestino en historial_estado -> DELETE 409
        Estado soloDestino = estados.saveAndFlush(Estado.builder()
                .codigo("SOLO_DESTINO").nombre("Solo Destino").orden(8)
                .esFinal(false).esSistema(false).activo(true).build());
        historial.saveAndFlush(HistorialEstado.builder()
                .solicitud(solicitud)
                .estadoOrigen(pendiente)
                .estadoDestino(soloDestino)
                .usuario(adminUsuario)
                .rolUsuario(adminUsuario.getRol().getNombre())
                .notaTecnica("Registro en historial destino")
                .build());

        mvc.perform(delete("/api/admin/estados/{id}", soloDestino.getId()).header("Authorization", admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("1 movimiento de historial")));

        // (b2) Referenciado únicamente como estadoOrigen en historial_estado -> DELETE 409
        Estado soloOrigen = estados.saveAndFlush(Estado.builder()
                .codigo("SOLO_ORIGEN").nombre("Solo Origen").orden(9)
                .esFinal(false).esSistema(false).activo(true).build());
        historial.saveAndFlush(HistorialEstado.builder()
                .solicitud(solicitud)
                .estadoOrigen(soloOrigen)
                .estadoDestino(pendiente)
                .usuario(adminUsuario)
                .rolUsuario(adminUsuario.getRol().getNombre())
                .notaTecnica("Registro en historial origen")
                .build());

        mvc.perform(delete("/api/admin/estados/{id}", soloOrigen.getId()).header("Authorization", admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("1 movimiento de historial")));
    }

    @Test
    void restringeAdminEstadosSoloAAdministradorYExponeCatalogoEstadosParaAutenticados() throws Exception {
        String admin = tokenDe("marcos.vidal@unmsm.edu.pe");
        String estudiante = tokenDe("andrea.mendoza@unmsm.edu.pe");
        Estado existente = estados.findByNombre(EstadoNombre.PENDIENTE).orElseThrow();

        // Sin token -> 401 Unauthorized en admin y en catálogo
        mvc.perform(get("/api/admin/estados")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/admin/estados")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"SIN_TOKEN\",\"nombre\":\"Sin token\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/catalogos/estados")).andExpect(status().isUnauthorized());

        // ESTUDIANTE, TECNICO y SUPERVISOR -> 403 Forbidden en todos los endpoints de /api/admin/estados
        String[] noAdmins = {
                estudiante,
                tokenDe("carlos.quispe@unmsm.edu.pe"),
                tokenDe("ronald.munayco@unmsm.edu.pe")
        };

        for (String token : noAdmins) {
            mvc.perform(get("/api/admin/estados").header("Authorization", token))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/api/admin/estados/{id}", existente.getId()).header("Authorization", token))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/api/admin/estados")
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"codigo\":\"NO_PERMITIDO\",\"nombre\":\"No permitido\"}"))
                    .andExpect(status().isForbidden());
            mvc.perform(put("/api/admin/estados/{id}", existente.getId())
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"codigo\":\"PENDIENTE\",\"nombre\":\"Pendiente\"}"))
                    .andExpect(status().isForbidden());
            mvc.perform(patch("/api/admin/estados/{id}/estado", existente.getId())
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"activo\":false}"))
                    .andExpect(status().isForbidden());
            mvc.perform(delete("/api/admin/estados/{id}", existente.getId()).header("Authorization", token))
                    .andExpect(status().isForbidden());
        }

        // Crear un estado personalizado activo y otro inactivo; GET /api/catalogos/estados solo expone activos ordenados
        mvc.perform(post("/api/admin/estados")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"ACTIVO_CUSTOM\",\"nombre\":\"Activo Custom\",\"orden\":7,\"activo\":true}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/admin/estados")
                        .header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"INACTIVO_CUSTOM\",\"nombre\":\"Inactivo Custom\",\"orden\":8,\"activo\":false}"))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/catalogos/estados").header("Authorization", estudiante))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].codigo").value(contains(
                        "PENDIENTE", "EN_REVISION", "ASIGNADO", "EN_PROCESO", "RESUELTO", "CERRADO", "ACTIVO_CUSTOM")))
                .andExpect(jsonPath("$[*].codigo").value(not(hasItem("INACTIVO_CUSTOM"))))
                .andExpect(jsonPath("$[0].esSistema").doesNotExist())
                .andExpect(jsonPath("$[0].activo").doesNotExist());
    }

    private String registrarSolicitud(String token, String asunto) throws Exception {
        long categoriaId = categorias.findByNombre("Soporte informático").orElseThrow().getId();
        long prioridadId = prioridades.findByNombre("Media").orElseThrow().getId();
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
