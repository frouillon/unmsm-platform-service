package gs.unmsm.platform.modules.triaje.service;

import java.util.List;

/** Sugerencia de triaje; no modifica la solicitud, solo se guarda y se muestra. */
public record ResultadoTriaje(
        String categoria,
        String prioridad,
        String resumen,
        double confianza,
        String origen,
        List<String> palabrasClave
) {
}
