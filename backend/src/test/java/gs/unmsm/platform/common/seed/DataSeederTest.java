package gs.unmsm.platform.common.seed;

import gs.unmsm.platform.common.config.AjustesEsquema;
import gs.unmsm.platform.modules.solicitud.model.Categoria;
import gs.unmsm.platform.modules.solicitud.model.Estado;
import gs.unmsm.platform.modules.solicitud.model.EstadoNombre;
import gs.unmsm.platform.modules.solicitud.model.Prioridad;
import gs.unmsm.platform.modules.solicitud.repository.CategoriaRepository;
import gs.unmsm.platform.modules.solicitud.repository.EstadoRepository;
import gs.unmsm.platform.modules.solicitud.repository.PrioridadRepository;
import gs.unmsm.platform.modules.usuario.model.RolNombre;
import gs.unmsm.platform.modules.usuario.model.Usuario;
import gs.unmsm.platform.modules.usuario.repository.AreaRepository;
import gs.unmsm.platform.modules.usuario.repository.RolRepository;
import gs.unmsm.platform.modules.usuario.repository.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class DataSeederTest {

    @Autowired RolRepository rolRepository;
    @Autowired AreaRepository areaRepository;
    @Autowired CategoriaRepository categoriaRepository;
    @Autowired PrioridadRepository prioridadRepository;
    @Autowired EstadoRepository estadoRepository;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired DataSeeder dataSeeder;
    @Autowired AjustesEsquema ajustesEsquema;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;

    @Test
    void cargaLosCatalogosBase() {
        assertThat(rolRepository.count()).isEqualTo(4);
        assertThat(areaRepository.count()).isEqualTo(5);
        assertThat(categoriaRepository.findByNombre("Soporte informático"))
                .hasValueSatisfying(c -> assertThat(c.getArea().getNombre()).isEqualTo("Tecnologías de la información"));
        assertThat(prioridadRepository.findByNombre("Urgente"))
                .hasValueSatisfying(p -> {
                    assertThat(p.getSlaDias()).isEqualTo(1);
                    assertThat(p.getDiasHabiles()).isFalse();
                    assertThat(p.getOrden()).isEqualTo(1);
                    assertThat(p.getActivo()).isTrue();
                });
        assertThat(prioridadRepository.findByNombre("Alta"))
                .hasValueSatisfying(p -> assertThat(p.getOrden()).isEqualTo(2));
        assertThat(prioridadRepository.findByNombre("Media"))
                .hasValueSatisfying(p -> assertThat(p.getOrden()).isEqualTo(3));
        assertThat(prioridadRepository.findByNombre("Baja"))
                .hasValueSatisfying(p -> assertThat(p.getOrden()).isEqualTo(4));
        verificarEstadoBase(EstadoNombre.PENDIENTE, "PENDIENTE", 1, false);
        verificarEstadoBase(EstadoNombre.EN_REVISION, "EN_REVISION", 2, false);
        verificarEstadoBase(EstadoNombre.ASIGNADO, "ASIGNADO", 3, false);
        verificarEstadoBase(EstadoNombre.EN_PROCESO, "EN_PROCESO", 4, false);
        verificarEstadoBase(EstadoNombre.RESUELTO, "RESUELTO", 5, false);
        verificarEstadoBase(EstadoNombre.CERRADO, "CERRADO", 6, true);
        assertThat(areaRepository.findByNombre("Tecnologías de la información"))
                .hasValueSatisfying(a -> assertThat(a.getResponsable().getNombres()).isEqualTo("Carlos Quispe"));
    }

    private void verificarEstadoBase(String nombre, String codigo, int orden, boolean esFinal) {
        assertThat(estadoRepository.findByNombre(nombre))
                .hasValueSatisfying(e -> {
                    assertThat(e.getCodigo()).isEqualTo(codigo);
                    assertThat(e.getOrden()).isEqualTo(orden);
                    assertThat(e.getEsFinal()).isEqualTo(esFinal);
                    assertThat(e.getEsSistema()).isTrue();
                    assertThat(e.getActivo()).isTrue();
                });
    }

    @Test
    void creaUsuariosDemoConCorreoInstitucional() {
        assertThat(usuarioRepository.count()).isGreaterThanOrEqualTo(18);
        assertThat(usuarioRepository.findByCorreoInstitucional("max.astuhuaman@unmsm.edu.pe"))
                .hasValueSatisfying(u -> {
                    assertThat(u.getRol().getNombre()).isEqualTo(RolNombre.ESTUDIANTE);
                    assertThat(passwordEncoder.matches("unmsm", u.getPasswordHash())).isTrue();
                });
        assertThat(usuarioRepository.findByCorreoInstitucional("favio.rouillon@unmsm.edu.pe"))
                .hasValueSatisfying(u -> assertThat(u.getRol().getNombre()).isEqualTo(RolNombre.TECNICO));
        assertThat(usuarioRepository.findByCorreoInstitucional("ronald.munayco@unmsm.edu.pe"))
                .hasValueSatisfying(u -> assertThat(u.getRol().getNombre()).isEqualTo(RolNombre.SUPERVISOR));
        assertThat(usuarioRepository.findByCorreoInstitucional("diego.guzman@unmsm.edu.pe"))
                .hasValueSatisfying(u -> assertThat(u.getRol().getNombre()).isEqualTo(RolNombre.ADMINISTRADOR));
        assertThat(usuarioRepository.findByCorreoInstitucional("kenner.tataje@unmsm.edu.pe"))
                .hasValueSatisfying(u -> assertThat(u.getNombres()).isEqualTo("Kenner Tataje"));
        assertThat(usuarioRepository.findByCorreoInstitucional("kenner.tataja@unmsm.edu.pe")).isEmpty();

        Usuario tecnica = usuarioRepository.findByCorreoInstitucional("diana.cardenas@unmsm.edu.pe").orElseThrow();
        assertThat(tecnica.getRol().getNombre()).isEqualTo(RolNombre.TECNICO);
        assertThat(tecnica.getArea().getNombre()).isEqualTo("Mantenimiento general");
        assertThat(passwordEncoder.matches("SanMarcos2026", tecnica.getPasswordHash())).isTrue();

        assertThat(usuarioRepository.findByCorreoInstitucional("jorge.vega@unmsm.edu.pe"))
                .hasValueSatisfying(u -> assertThat(u.getActivo()).isFalse());
    }

    @Test
    void normalizaElCorreo() {
        assertThat(DataSeeder.correoInstitucional("Lucía  Ramos")).isEqualTo("lucia.ramos@unmsm.edu.pe");
    }

    @Test
    void noSobrescribeRequiereUbicacionSiFueModificadoPorAdmin() {
        Categoria mantenimiento = categoriaRepository.findByNombre("Mantenimiento").orElseThrow();
        mantenimiento.setRequiereUbicacion(true);
        categoriaRepository.saveAndFlush(mantenimiento);

        dataSeeder.run(new DefaultApplicationArguments());

        assertThat(categoriaRepository.findByNombre("Mantenimiento"))
                .hasValueSatisfying(c -> assertThat(c.getRequiereUbicacion()).isTrue());
    }

    @Test
    void noSobrescribeCambiosDeAdminEnPrioridadesAlReejecutarSeedYAjustesEsquema() {
        Prioridad urgente = prioridadRepository.findByNombre("Urgente").orElseThrow();
        urgente.setSlaDias(2);
        urgente.setDiasHabiles(true);
        urgente.setOrden(10);
        urgente.setActivo(false);
        prioridadRepository.saveAndFlush(urgente);

        ajustesEsquema.completarPrioridadesHeredadas();
        dataSeeder.run(new DefaultApplicationArguments());
        entityManager.flush();
        entityManager.clear();

        assertThat(prioridadRepository.findByNombre("Urgente"))
                .hasValueSatisfying(p -> {
                    assertThat(p.getSlaDias()).isEqualTo(2);
                    assertThat(p.getDiasHabiles()).isTrue();
                    assertThat(p.getOrden()).isEqualTo(10);
                    assertThat(p.getActivo()).isFalse();
                });
    }

    @Test
    void completaOrdenYActivoNulosEnPrioridadesHeredadasConAjustesEsquema() {
        Prioridad baja = prioridadRepository.findByNombre("Baja").orElseThrow();
        Prioridad heredada = prioridadRepository.saveAndFlush(Prioridad.builder()
                .nombre("Heredada sin orden")
                .slaDias(5)
                .diasHabiles(true)
                .orden(null)
                .activo(null)
                .build());
        jdbc.update("update prioridad set orden = null, activo = null where id = ?", baja.getId());
        entityManager.flush();
        entityManager.clear();

        ajustesEsquema.completarPrioridadesHeredadas();

        assertThat(prioridadRepository.findById(baja.getId()))
                .hasValueSatisfying(p -> {
                    assertThat(p.getOrden()).isEqualTo(4);
                    assertThat(p.getActivo()).isTrue();
                });
        assertThat(prioridadRepository.findById(heredada.getId()))
                .hasValueSatisfying(p -> {
                    assertThat(p.getOrden()).isEqualTo(5);
                    assertThat(p.getActivo()).isTrue();
                });
    }

    @Test
    void completaOrdenYActivoNulosEnPrioridadesBaseConDataSeeder() {
        Prioridad alta = prioridadRepository.findByNombre("Alta").orElseThrow();
        jdbc.update("update prioridad set orden = null, activo = null where id = ?", alta.getId());
        entityManager.flush();
        entityManager.clear();

        dataSeeder.run(new DefaultApplicationArguments());
        entityManager.flush();
        entityManager.clear();

        assertThat(prioridadRepository.findById(alta.getId()))
                .hasValueSatisfying(p -> {
                    assertThat(p.getOrden()).isEqualTo(2);
                    assertThat(p.getActivo()).isTrue();
                });
    }

    @Test
    void completaColumnasNulasEnEstadosBaseYHeredadosConAjustesEsquema() {
        Estado pendiente = estadoRepository.findByNombre(EstadoNombre.PENDIENTE).orElseThrow();
        Estado cerrado = estadoRepository.findByNombre(EstadoNombre.CERRADO).orElseThrow();
        Estado heredado = estadoRepository.saveAndFlush(Estado.builder()
                .codigo(null)
                .nombre("Heredado previo")
                .descripcion(null)
                .orden(9)
                .esFinal(null)
                .esSistema(null)
                .activo(null)
                .build());

        jdbc.update(
                "update estado set codigo = null, es_sistema = null, es_final = null, activo = null where id in (?, ?)",
                pendiente.getId(), cerrado.getId());
        entityManager.flush();
        entityManager.clear();

        ajustesEsquema.completarEstadosHeredados();

        assertThat(estadoRepository.findById(pendiente.getId()))
                .hasValueSatisfying(e -> {
                    assertThat(e.getCodigo()).isEqualTo("PENDIENTE");
                    assertThat(e.getEsSistema()).isTrue();
                    assertThat(e.getEsFinal()).isFalse();
                    assertThat(e.getActivo()).isTrue();
                });
        assertThat(estadoRepository.findById(cerrado.getId()))
                .hasValueSatisfying(e -> {
                    assertThat(e.getCodigo()).isEqualTo("CERRADO");
                    assertThat(e.getEsSistema()).isTrue();
                    assertThat(e.getEsFinal()).isTrue();
                    assertThat(e.getActivo()).isTrue();
                });
        assertThat(estadoRepository.findById(heredado.getId()))
                .hasValueSatisfying(e -> {
                    assertThat(e.getCodigo()).isEqualTo("ESTADO_" + heredado.getId());
                    assertThat(e.getEsSistema()).isFalse();
                    assertThat(e.getEsFinal()).isFalse();
                    assertThat(e.getActivo()).isTrue();
                });
    }

    @Test
    void noSobrescribeDescripcionEditadaOVaciadaDeEstadosAlReejecutarAjustesYSeed() {
        Estado pendiente = estadoRepository.findByNombre(EstadoNombre.PENDIENTE).orElseThrow();
        Estado resuelto = estadoRepository.findByNombre(EstadoNombre.RESUELTO).orElseThrow();
        pendiente.setDescripcion("Descripción personalizada por el administrador.");
        resuelto.setDescripcion(null);
        estadoRepository.saveAndFlush(pendiente);
        estadoRepository.saveAndFlush(resuelto);

        ajustesEsquema.completarEstadosHeredados();
        dataSeeder.run(new DefaultApplicationArguments());
        entityManager.flush();
        entityManager.clear();

        assertThat(estadoRepository.findById(pendiente.getId()))
                .hasValueSatisfying(e -> assertThat(e.getDescripcion())
                        .isEqualTo("Descripción personalizada por el administrador."));
        assertThat(estadoRepository.findById(resuelto.getId()))
                .hasValueSatisfying(e -> assertThat(e.getDescripcion()).isNull());
    }
}
