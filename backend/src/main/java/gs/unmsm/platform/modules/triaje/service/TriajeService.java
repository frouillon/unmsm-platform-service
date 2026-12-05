package gs.unmsm.platform.modules.triaje.service;

import gs.unmsm.platform.modules.solicitud.model.Categoria;
import gs.unmsm.platform.modules.solicitud.model.Prioridad;
import gs.unmsm.platform.modules.solicitud.model.Solicitud;
import gs.unmsm.platform.modules.solicitud.repository.CategoriaRepository;
import gs.unmsm.platform.modules.solicitud.repository.PrioridadRepository;
import gs.unmsm.platform.modules.solicitud.repository.SolicitudRepository;
import gs.unmsm.platform.modules.triaje.event.SolicitudCreadaEvent;
import gs.unmsm.platform.modules.triaje.model.TriajeSolicitud;
import gs.unmsm.platform.modules.triaje.repository.TriajeSolicitudRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Ejecuta el triaje de una solicitud recién creada. Nunca modifica la solicitud:
 * la sugerencia se guarda aparte para que el personal la revise.
 */
@Service
public class TriajeService {

    private static final Logger log = LoggerFactory.getLogger(TriajeService.class);

    private final TriajeSolicitudRepository triajes;
    private final SolicitudRepository solicitudes;
    private final CategoriaRepository categorias;
    private final PrioridadRepository prioridades;
    private final GeminiTriajeClient gemini;
    private final TriajeHeuristico heuristico;
    private final Clock clock;
    private final boolean habilitado;

    public TriajeService(TriajeSolicitudRepository triajes,
                         SolicitudRepository solicitudes,
                         CategoriaRepository categorias,
                         PrioridadRepository prioridades,
                         GeminiTriajeClient gemini,
                         TriajeHeuristico heuristico,
                         Clock clock,
                         @Value("${app.triaje.habilitado:true}") boolean habilitado) {
        this.triajes = triajes;
        this.solicitudes = solicitudes;
        this.categorias = categorias;
        this.prioridades = prioridades;
        this.gemini = gemini;
        this.heuristico = heuristico;
        this.clock = clock;
        this.habilitado = habilitado;
    }

    @Transactional
    public void analizar(SolicitudCreadaEvent evento) {
        if (!habilitado || triajes.existsBySolicitudId(evento.solicitudId())) {
            return;
        }

        List<Categoria> categoriasActivas = categorias.findByActivoTrueAndAreaActivoTrueOrderByNombreAsc();
        List<Prioridad> prioridadesActivas = prioridades.listarActivasOrdenadas();
        List<String> nombresCategorias = categoriasActivas.stream().map(Categoria::getNombre).toList();
        List<String> nombresPrioridades = prioridadesActivas.stream().map(Prioridad::getNombre).toList();

        ResultadoTriaje resultado = null;
        if (gemini.disponible()) {
            try {
                resultado = gemini.analizar(evento.asunto(), evento.descripcion(),
                        nombresCategorias, nombresPrioridades);
            } catch (Exception e) {
                log.warn("Triaje LLM no disponible para la solicitud {}: {}", evento.codigo(), e.getMessage());
            }
        }
        if (resultado == null) {
            resultado = heuristico.analizar(evento.asunto(), evento.descripcion(),
                    nombresCategorias, nombresPrioridades, evento.categoriaActual(), evento.prioridadActual());
        }

        String nombreCategoria = resultado.categoria() == null ? evento.categoriaActual() : resultado.categoria();
        String nombrePrioridad = resultado.prioridad() == null ? evento.prioridadActual() : resultado.prioridad();

        Categoria categoria = buscarCategoria(categoriasActivas, nombreCategoria);
        Prioridad prioridad = buscarPrioridad(prioridadesActivas, nombrePrioridad);
        if (categoria == null && prioridad == null) {
            return;
        }

        Solicitud solicitud = solicitudes.findById(evento.solicitudId()).orElse(null);
        if (solicitud == null) {
            return;
        }

        String palabras = null;
        if (resultado.palabrasClave() != null && !resultado.palabrasClave().isEmpty()) {
            palabras = String.join(", ", resultado.palabrasClave());
            if (palabras.length() > 255) {
                palabras = palabras.substring(0, 255);
            }
        }
        triajes.save(TriajeSolicitud.builder()
                .solicitud(solicitud)
                .categoriaSugerida(categoria)
                .prioridadSugerida(prioridad)
                .resumen(resultado.resumen())
                .confianza(resultado.confianza())
                .origen(resultado.origen())
                .palabrasClave(palabras == null || palabras.isBlank() ? null : palabras)
                .fechaCreacion(LocalDateTime.now(clock))
                .build());
    }

    @Transactional(readOnly = true)
    public Optional<TriajeSolicitud> obtener(Long solicitudId) {
        return triajes.findBySolicitudId(solicitudId);
    }

    private static Categoria buscarCategoria(List<Categoria> categorias, String nombre) {
        return categorias.stream()
                .filter(c -> c.getNombre().equalsIgnoreCase(nombre))
                .findFirst()
                .orElse(null);
    }

    private static Prioridad buscarPrioridad(List<Prioridad> prioridades, String nombre) {
        return prioridades.stream()
                .filter(p -> p.getNombre().equalsIgnoreCase(nombre))
                .findFirst()
                .orElse(null);
    }
}
