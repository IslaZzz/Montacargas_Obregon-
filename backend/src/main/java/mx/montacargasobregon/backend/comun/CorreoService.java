package mx.montacargasobregon.backend.comun;

import java.io.UnsupportedEncodingException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * Envío genérico de un correo con un PDF adjunto (HU-19).
 * Usa la misma cuenta que la carta responsiva (MAIL_* en .env).
 * Si no está configurada responde 503; si falla el servidor de correo, 502. En ambos casos no se envía nada.
 */
@Service
public class CorreoService {

    private static final Logger log = LoggerFactory.getLogger(CorreoService.class);

    private final ObjectProvider<JavaMailSender> servidores;
    private final String host;
    private final String remitente;
    private final String usuario;

    public CorreoService(ObjectProvider<JavaMailSender> servidores,
                         @Value("${spring.mail.host:}") String host,
                         @Value("${montacargas.correo.remitente:}") String remitente,
                         @Value("${spring.mail.username:}") String usuario) {
        this.servidores = servidores;
        this.host = host;
        this.remitente = remitente == null ? "" : remitente.strip();
        this.usuario = usuario == null ? "" : usuario.strip();
    }

    public void enviarConPdf(String para, String asunto, String mensaje,
                             String nombrePdf, byte[] pdf) {
        JavaMailSender servidor = servidores.getIfAvailable();
        if (servidor == null || host == null || host.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El servicio de correo no está configurado.");
        }

        try {
            MimeMessage correo = servidor.createMimeMessage();
            MimeMessageHelper partes = new MimeMessageHelper(correo, true, "UTF-8");
            ponerRemitente(partes);
            partes.setTo(para);
            partes.setSubject(asunto);
            partes.setText(mensaje);
            partes.addAttachment(nombrePdf, new ByteArrayResource(pdf), "application/pdf");
            servidor.send(correo);
        } catch (MailException | MessagingException | UnsupportedEncodingException ex) {
            log.warn("No se pudo enviar el correo «{}» a {}: {} {}", asunto, para,
                    ex.getClass().getSimpleName(), ex.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No hubo conexión con el servicio de correo.");
        }
    }

    // Igual que en la carta: "Nombre <correo>" o "correo" se usa tal cual; "Nombre" solo va junto a MAIL_USER
    private void ponerRemitente(MimeMessageHelper partes)
            throws MessagingException, UnsupportedEncodingException {
        if (remitente.contains("@")) {
            partes.setFrom(remitente);
        } else if (!usuario.isEmpty()) {
            if (remitente.isEmpty()) {
                partes.setFrom(usuario);
            } else {
                partes.setFrom(usuario, remitente);
            }
        }
    }
}