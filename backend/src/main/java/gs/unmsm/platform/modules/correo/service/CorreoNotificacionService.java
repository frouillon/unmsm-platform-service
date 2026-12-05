package gs.unmsm.platform.modules.correo.service;

import gs.unmsm.platform.modules.correo.event.SolicitudActualizadaEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.util.Objects;

/**
 * Redacta y envía los correos de cambio de estado y asignación.
 * No repite el aviso al usuario que ejecutó la acción.
 */
@Service
@RequiredArgsConstructor
public class CorreoNotificacionService {

    private final CorreoService correo;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    public void avisarActualizacion(SolicitudActualizadaEvent evento) {
        String asunto = "Solicitud %s: %s".formatted(evento.codigo(), evento.estadoDestino());

        if (destinatarioValido(evento.solicitanteCorreo(), evento.actorCorreo())) {
            enviar(evento.solicitanteCorreo(), evento.solicitanteNombre(), asunto,
                    "La solicitud %s que registraste pasó a %s.".formatted(evento.codigo(), evento.estadoDestino()),
                    evento.codigo());
        }

        if (evento.asignacion()
                && destinatarioValido(evento.tecnicoCorreo(), evento.actorCorreo())
                && !Objects.equals(evento.tecnicoCorreo(), evento.solicitanteCorreo())) {
            enviar(evento.tecnicoCorreo(), evento.tecnicoNombre(),
                    "Te asignaron la solicitud %s".formatted(evento.codigo()),
                    "Se te asignó la solicitud %s: %s.".formatted(evento.codigo(), evento.asunto()),
                    evento.codigo());
        }
    }

    private boolean destinatarioValido(String destino, String actor) {
        return destino != null && !destino.isBlank() && !destino.equalsIgnoreCase(actor);
    }

    private void enviar(String destino, String nombre, String asunto, String mensaje, String codigo) {
        String saludo = nombre == null || nombre.isBlank() ? "Hola" : "Hola, " + nombre;
        String enlace = frontendUrl.replaceAll("/+$", "") + "/solicitudes/" + codigo;
        String texto = saludo + ":\n\n" + mensaje + "\n\nVer detalle: " + enlace
                + "\n\nSan Marcos Servicios";
        String html = """
                <p>%s:</p>
                <p>%s</p>
                <p><a href="%s">Ver el detalle de la solicitud</a></p>
                <p>San Marcos Servicios</p>
                """.formatted(
                HtmlUtils.htmlEscape(saludo),
                HtmlUtils.htmlEscape(mensaje),
                HtmlUtils.htmlEscape(enlace));
        correo.enviar(destino, asunto, texto, html);
    }
}
