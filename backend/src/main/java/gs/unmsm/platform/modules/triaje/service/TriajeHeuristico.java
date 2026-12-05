package gs.unmsm.platform.modules.triaje.service;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Triaje local de respaldo cuando el proveedor LLM no está configurado o falla.
 * Es deliberadamente simple y determinista: puntúa palabras clave del asunto y la descripción.
 */
@Component
public class TriajeHeuristico {

    private static final Map<String, List<String>> PISTAS_CATEGORIA = new LinkedHashMap<>();
    private static final List<String> PALABRAS_URGENTES = List.of(
            "urgente", "emergencia", "peligro", "riesgo", "incendio", "chispa", "humo",
            "fuga", "inundacion", "sin agua", "sin luz", "cortocircuito", "derrumbe");
    private static final List<String> PALABRAS_ALTAS = List.of(
            "no funciona", "no enciende", "no prende", "bloqueado", "bloquea", "paraliza",
            "caido", "caida", "varios usuarios", "todo el aula", "examen", "clase", "no responde");

    static {
        PISTAS_CATEGORIA.put("soporte", List.of(
                "computadora", "pc", "laptop", "internet", "wifi", "red", "software", "sistema",
                "contrasena", "correo", "impresora", "proyector", "pantalla", "cable", "usb"));
        PISTAS_CATEGORIA.put("mantenimiento", List.of(
                "limpieza", "fuga", "agua", "luminaria", "foco", "puerta", "silla", "mesa",
                "escritorio", "bano", "electricidad", "tomacorriente", "aire", "ventilador"));
        PISTAS_CATEGORIA.put("infraestructura", List.of(
                "pared", "techo", "piso", "construccion", "obra", "pabellon", "estructura",
                "ventana", "escalera", "columna", "tejado"));
        PISTAS_CATEGORIA.put("administrativa", List.of(
                "matricula", "constancia", "certificado", "tramite", "documento", "secretaria",
                "nota", "record", "record academico", "pago", "recibo"));
        PISTAS_CATEGORIA.put("reserva", List.of(
                "reserva", "ambiente", "aula", "laboratorio", "horario", "sala", "auditorio",
                "espacio", "disponibilidad"));
    }

    public ResultadoTriaje analizar(String asunto, String descripcion,
                                    List<String> categoriasDisponibles,
                                    List<String> prioridadesDisponibles,
                                    String categoriaActual, String prioridadActual) {
        String texto = normalizar((asunto == null ? "" : asunto) + " " + (descripcion == null ? "" : descripcion));
        List<String> palabras = extraerPalabras(texto);

        String categoria = coincidirCategoria(texto, categoriasDisponibles).orElse(categoriaActual);
        boolean categoriaCoincide = !categoria.equalsIgnoreCase(categoriaActual);

        String prioridad = prioridadActual;
        boolean prioridadCoincide = false;
        if (contieneAlguna(texto, PALABRAS_URGENTES)) {
            Optional<String> urgente = buscarPrioridad(prioridadesDisponibles, "urgente");
            if (urgente.isPresent()) {
                prioridad = urgente.get();
                prioridadCoincide = true;
            }
        } else if (contieneAlguna(texto, PALABRAS_ALTAS)) {
            Optional<String> alta = buscarPrioridad(prioridadesDisponibles, "alta");
            if (alta.isPresent()) {
                prioridad = alta.get();
                prioridadCoincide = true;
            }
        }

        double confianza = 0.35;
        if (categoriaCoincide) {
            confianza += 0.2;
        }
        if (prioridadCoincide) {
            confianza += 0.15;
        }
        confianza = Math.min(0.75, confianza);

        String resumen = recortar((asunto == null || asunto.isBlank() ? descripcion : asunto), 240);
        return new ResultadoTriaje(categoria, prioridad, resumen, confianza, "HEURISTICO", palabras);
    }

    private Optional<String> coincidirCategoria(String texto, List<String> disponibles) {
        if (disponibles == null || disponibles.isEmpty()) {
            return Optional.empty();
        }
        String mejor = null;
        int mejorPuntaje = 0;
        for (String candidata : disponibles) {
            String clave = normalizar(candidata);
            int puntaje = 0;
            for (Map.Entry<String, List<String>> pista : PISTAS_CATEGORIA.entrySet()) {
                if (clave.contains(pista.getKey()) && contieneAlguna(texto, pista.getValue())) {
                    puntaje++;
                }
            }
            if (puntaje > mejorPuntaje) {
                mejorPuntaje = puntaje;
                mejor = candidata;
            }
        }
        return Optional.ofNullable(mejor);
    }

    private Optional<String> buscarPrioridad(List<String> disponibles, String fragmento) {
        if (disponibles == null) {
            return Optional.empty();
        }
        return disponibles.stream()
                .filter(p -> normalizar(p).contains(fragmento))
                .findFirst();
    }

    private static boolean contieneAlguna(String texto, List<String> claves) {
        for (String clave : claves) {
            if (texto.contains(clave)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> extraerPalabras(String texto) {
        List<String> resultado = new ArrayList<>();
        for (String palabra : texto.split("[^a-z0-9]+")) {
            if (palabra.length() >= 5 && !resultado.contains(palabra)) {
                resultado.add(palabra);
            }
            if (resultado.size() >= 5) {
                break;
            }
        }
        return resultado;
    }

    static String normalizar(String valor) {
        if (valor == null) {
            return "";
        }
        String sinTildes = Normalizer.normalize(valor, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinTildes.toLowerCase(Locale.ROOT).trim();
    }

    private static String recortar(String valor, int maximo) {
        if (valor == null) {
            return "";
        }
        String limpio = valor.strip();
        return limpio.length() <= maximo ? limpio : limpio.substring(0, maximo - 3) + "...";
    }
}
