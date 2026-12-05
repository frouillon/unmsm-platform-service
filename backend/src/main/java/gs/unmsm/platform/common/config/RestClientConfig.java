package gs.unmsm.platform.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * Define beans de infraestructura que el starter `spring-boot-starter-webmvc`
 * no auto-configura y que sí requieren los clientes HTTP de la aplicación:
 * el {@link RestClient.Builder} y el {@link ObjectMapper} que usa el cliente de
 * triaje (Gemini). Sin ellos, el contexto de Spring no puede iniciarse.
 */
@Configuration
public class RestClientConfig {

    @Bean
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }

    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }
}
