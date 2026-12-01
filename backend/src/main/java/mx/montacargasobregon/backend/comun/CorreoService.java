package mx.montacargasobregon.backend.comun;

import java.io.UnsupportedEncodingException;
import java.util.List;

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
 * Envío genérico de correos con archivos adjuntos: cotización (HU-19), carta responsiva (OHU-04)
 * y facturas (HU-25). La cuenta sale de las variables MAIL_* del .env.
 * Si no está configurada responde 503; si falla el servidor de correo, 502. En ambos casos no se envía nada.
 */
@Service
public class CorreoService {

    /** Un archivo adjunto: nombre, tipo (application/pdf, application/xml...) y contenido. */
    public record Adjunto(String nombre, String tipo, byte[] contenido) {
    }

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

    /** Un correo con un solo PDF adjunto (cotización y carta responsiva). */
    public void enviarConPdf(String para, String asunto, String mensaje,
                             String nombrePdf, byte[] pdf) {
        enviar(para, asunto, mensaje, List.of(new Adjunto(nombrePdf, "application/pdf", pdf)));
    }

    /** Un correo con uno o varios adjuntos (la factura lleva PDF y XML, HU-25). */
    public void enviar(String para, String asunto, String mensaje, List<Adjunto> adjuntos) {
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
            for (Adjunto adjunto : adjuntos) {
                partes.addAttachment(adjunto.nombre(), new ByteArrayResource(adjunto.contenido()), adjunto.tipo());
            }
            servidor.send(correo);
        } catch (MailException | MessagingException | UnsupportedEncodingException ex) {
            log.warn("No se pudo enviar el correo «{}» a {}: {} {}", asunto, para,
                    ex.getClass().getSimpleName(), ex.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "No hubo conexión con el servicio de correo.");
        }
    }

    // "Nombre <correo>" o "correo" se usa tal cual; "Nombre" solo va junto a la cuenta (MAIL_USER)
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