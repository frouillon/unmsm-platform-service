package gs.unmsm.platform.modules.triaje.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Cliente mínimo para Gemini. No registra la API key ni el contenido de la solicitud.
 * Si no hay API key configurada, {@link #disponible()} devuelve false y se usa el fallback local.
 */
@Component
public class GeminiTriajeClient {

    private final RestClient rest;
    private final ObjectMapper json;
    private final String apiKey;
    private final String modelo;
    private final String baseUrl;

    public GeminiTriajeClient(RestClient.Builder builder,
                              ObjectMapper json,
                              @Value("${app.triaje.api-key:}") String apiKey,
                              @Value("${app.triaje.modelo:gemini-2.0-flash}") String modelo,
                              @Value("${app.triaje.base-url:https://generativelanguage.googleapis.com}") String baseUrl,
                              @Value("${app.triaje.timeout-segundos:8}") int timeoutSegundos) {
        this.json = json;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.modelo = modelo;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Math.max(1, timeoutSegundos) * 1000);
        factory.setReadTimeout(Math.max(1, timeoutSegundos) * 1000);
        this.rest = builder.requestFactory(factory).build();
    }

    public boolean disponible() {
        return !apiKey.isBlank();
    }

    public ResultadoTriaje analizar(String asunto, String descripcion,
                                    List<String> categorias, List<String> prioridades) {
        String prompt = """
                Eres un asistente de mesa de ayuda de una universidad. Clasifica la siguiente solicitud.
                Debes elegir la categoría EXACTAMENTE de esta lista: %s.
                Debes elegir la prioridad EXACTAMENTE de esta lista: %s.
                Devuelve solo un JSON válido con las claves: categoria, prioridad, resumen (máx. 240 caracteres),
                confianza (número entre 0 y 1) y palabrasClave (lista de hasta 5 palabras).
                Solicitud:
                Asunto: %s
                Descripción: %s
                """.formatted(String.join(", ", categorias), String.join(", ", prioridades),
                asunto, descripcion);

        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of("temperature", 0.1, "responseMimeType", "application/json"));

        String respuesta = rest.post()
                .uri(baseUrl + "/v1beta/models/" + modelo + ":generateContent?key=" + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

        return parsear(respuesta, categorias, prioridades);
    }

    private ResultadoTriaje parsear(String respuesta, List<String> categorias, List<String> prioridades) {
        try {
            JsonNode raiz = json.readTree(respuesta);
            String texto = raiz.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText("");
            String limpio = limpiarJson(texto);
            JsonNode datos = json.readTree(limpio);

            String categoria = validarOpcion(datos.path("categoria").asText(null), categorias);
            String prioridad = validarOpcion(datos.path("prioridad").asText(null), prioridades);
            String resumen = datos.path("resumen").asText("");
            if (resumen.length() > 240) {
                resumen = resumen.substring(0, 237) + "...";
            }
            double confianza = datos.path("confianza").asDouble(0.6);
            List<String> palabras = new ArrayList<>();
            datos.path("palabrasClave").forEach(n -> {
                if (palabras.size() < 5) {
                    palabras.add(n.asText());
                }
            });
            return new ResultadoTriaje(categoria, prioridad, resumen,
                    Math.max(0, Math.min(1, confianza)), "LLM", palabras);
        } catch (Exception e) {
            throw new IllegalStateException("Respuesta de triaje inválida", e);
        }
    }

    private static String limpiarJson(String texto) {
        String limpio = texto.strip();
        if (limpio.startsWith("```")) {
            int salto = limpio.indexOf('\n');
            limpio = salto >= 0 ? limpio.substring(salto + 1) : limpio;
            if (limpio.endsWith("```")) {
                limpio = limpio.substring(0, limpio.length() - 3);
            }
        }
        return limpio.strip();
    }

    private static String validarOpcion(String valor, List<String> opciones) {
        if (valor == null) {
            return null;
        }
        for (String opcion : opciones) {
            if (opcion.equalsIgnoreCase(valor.strip())) {
                return opcion;
            }
        }
        return null;
    }
}
