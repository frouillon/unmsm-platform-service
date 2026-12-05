package gs.unmsm.platform.modules.correo.service;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * Envío de correos por SMTP. Si no hay transporte configurado o el envío falla,
 * registra una advertencia y devuelve {@code false}: nunca propaga la excepción.
 */
@Slf4j
@Service
public class CorreoService {

    private final ObjectProvider<JavaMailSender> mailSender;
    private final boolean habilitado;
    private final String remitente;

    public CorreoService(ObjectProvider<JavaMailSender> mailSender,
                         @Value("${app.correo.habilitado:false}") boolean habilitado,
                         @Value("${app.correo.from:no-reply@unmsm.edu.pe}") String remitente) {
        this.mailSender = mailSender;
        this.habilitado = habilitado;
        this.remitente = remitente;
    }

    public boolean enviar(String destino, String asunto, String texto, String html) {
        if (destino == null || destino.isBlank()) {
            return false;
        }
        JavaMailSender sender = mailSender.getIfAvailable();
        if (!habilitado || sender == null) {
            log.info("Correo no enviado (SMTP deshabilitado): {}", asunto);
            return false;
        }
        try {
            MimeMessage mensaje = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensaje, true, "UTF-8");
            helper.setFrom(remitente);
            helper.setTo(destino);
            helper.setSubject(asunto);
            helper.setText(texto, html);
            sender.send(mensaje);
            log.info("Correo enviado: {}", asunto);
            return true;
        } catch (Exception ex) {
            log.warn("No se pudo enviar el correo '{}': {}", asunto, ex.getMessage());
            return false;
        }
    }
}
