package gs.unmsm.platform.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Habilita las tareas asíncronas usadas para enviar correos y ejecutar el triaje LLM
 * fuera de la transacción de la solicitud. Si fallan, nunca revierten la operación principal.
 */
@Configuration
@EnableAsync
public class AsyncConfig {
}
