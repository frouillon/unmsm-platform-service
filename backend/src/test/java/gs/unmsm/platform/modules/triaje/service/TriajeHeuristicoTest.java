package gs.unmsm.platform.modules.triaje.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Triaje de respaldo: clasifica por palabras clave cuando no hay proveedor LLM.
 * Técnica: caja negra con clases de equivalencia (coincidencia vs. sin coincidencia).
 */
class TriajeHeuristicoTest {

    private final TriajeHeuristico heuristico = new TriajeHeuristico();
    private final List<String> categorias = List.of("Soporte informático", "Mantenimiento", "Infraestructura");
    private final List<String> prioridades = List.of("Baja", "Media", "Alta", "Urgente");

    @Test
    void detectaCategoriaYPrioridadUrgentePorPalabrasClave() {
        ResultadoTriaje resultado = heuristico.analizar(
                "No hay agua en el baño",
                "Hay una fuga e inundación en el baño del pabellón.",
                categorias, prioridades, "Soporte informático", "Media");

        assertThat(resultado.categoria()).isEqualTo("Mantenimiento");
        assertThat(resultado.prioridad()).isEqualTo("Urgente");
        assertThat(resultado.origen()).isEqualTo("HEURISTICO");
        assertThat(resultado.confianza()).isBetween(0.5, 0.75);
        assertThat(resultado.palabrasClave()).isNotEmpty();
    }

    @Test
    void sinCoincidenciasMantieneLaCategoriaYPrioridadElegidas() {
        ResultadoTriaje resultado = heuristico.analizar(
                "Consulta general", "Necesito información sobre el servicio.",
                categorias, prioridades, "Soporte informático", "Baja");

        assertThat(resultado.categoria()).isEqualTo("Soporte informático");
        assertThat(resultado.prioridad()).isEqualTo("Baja");
        assertThat(resultado.confianza()).isEqualTo(0.35);
    }
}
