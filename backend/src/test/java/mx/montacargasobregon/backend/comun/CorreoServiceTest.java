package mx.montacargasobregon.backend.comun;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.server.ResponseStatusException;

import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import mx.montacargasobregon.backend.comun.CorreoService.Adjunto;

class CorreoServiceTest {

    private static final byte[] PDF = "%PDF-1.4 prueba".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] XML = "<?xml version=\"1.0\"?><cfdi/>".getBytes(StandardCharsets.US_ASCII);

    private JavaMailSender servidor;
    private ObjectProvider<JavaMailSender> servidores;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void preparar() {
        servidor = mock(JavaMailSender.class);
        when(servidor.createMimeMessage()).thenAnswer(i -> new MimeMessage((Session) null));
        servidores = mock(ObjectProvider.class);
        when(servidores.getIfAvailable()).thenReturn(servidor);
    }

    // El correo tal como sale, para revisar los adjuntos
    private String crudo(MimeMessage mensaje) throws Exception {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        mensaje.writeTo(salida);
        return salida.toString(StandardCharsets.US_ASCII);
    }

    @Test
    void enviaElCorreoConElPdfAdjunto() throws Exception {
        CorreoService correo = new CorreoService(servidores, "smtp.ejemplo.com", "rentas@ejemplo.com", "");

        correo.enviarConPdf("juan.perez@ejemplo.com", "Cotización COT-0004", "Hola Juan.", "COT-0004.pdf", PDF);

        ArgumentCaptor<MimeMessage> enviado = ArgumentCaptor.forClass(MimeMessage.class);
        verify(servidor).send(enviado.capture());
        MimeMessage mensaje = enviado.getValue();
        assertEquals("juan.perez@ejemplo.com", mensaje.getAllRecipients()[0].toString());
        assertEquals("rentas@ejemplo.com", mensaje.getFrom()[0].toString());
        assertEquals("Cotización COT-0004", mensaje.getSubject());
        assertTrue(crudo(mensaje).contains("COT-0004.pdf"));
    }

    @Test
    void enviaVariosAdjuntosEnElMismoCorreo() throws Exception {
        CorreoService correo = new CorreoService(servidores, "smtp.ejemplo.com", "rentas@ejemplo.com", "");

        correo.enviar("juan.perez@ejemplo.com", "Factura F-001", "Hola Juan.", List.of(
                new Adjunto("F-001.pdf", "application/pdf", PDF),
                new Adjunto("F-001.xml", "application/xml", XML)));

        ArgumentCaptor<MimeMessage> enviado = ArgumentCaptor.forClass(MimeMessage.class);
        verify(servidor).send(enviado.capture());
        String texto = crudo(enviado.getValue());
        assertTrue(texto.contains("F-001.pdf"));
        assertTrue(texto.contains("F-001.xml"));
    }

    @Test
    void sinRemitenteSeUsaLaCuentaDelCorreo() throws Exception {
        CorreoService correo = new CorreoService(servidores, "smtp.gmail.com", "", "cartas@gmail.com");

        correo.enviarConPdf("juan.perez@ejemplo.com", "Asunto", "Hola", "archivo.pdf", PDF);

        ArgumentCaptor<MimeMessage> enviado = ArgumentCaptor.forClass(MimeMessage.class);
        verify(servidor).send(enviado.capture());
        assertEquals("cartas@gmail.com", enviado.getValue().getFrom()[0].toString());
    }

    @Test
    void siElRemitenteEsSoloUnNombreVaJuntoALaCuenta() throws Exception {
        CorreoService correo = new CorreoService(servidores, "smtp.gmail.com", "Montacargas Obregón",
                "cartas@gmail.com");

        correo.enviarConPdf("juan.perez@ejemplo.com", "Asunto", "Hola", "archivo.pdf", PDF);

        ArgumentCaptor<MimeMessage> enviado = ArgumentCaptor.forClass(MimeMessage.class);
        verify(servidor).send(enviado.capture());
        InternetAddress de = (InternetAddress) enviado.getValue().getFrom()[0];
        assertEquals("cartas@gmail.com", de.getAddress());
        assertEquals("Montacargas Obregón", de.getPersonal());
    }

    @Test
    void sinConfigurarElCorreoResponde503() {
        CorreoService correo = new CorreoService(servidores, "", "", "");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> correo.enviarConPdf("juan.perez@ejemplo.com", "Asunto", "Hola", "archivo.pdf", PDF));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
        verify(servidor, never()).send(any(MimeMessage.class));
    }

    @Test
    void siFallaElServidorResponde502() {
        doThrow(new MailSendException("Connection refused")).when(servidor).send(any(MimeMessage.class));
        CorreoService correo = new CorreoService(servidores, "smtp.ejemplo.com", "", "");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> correo.enviarConPdf("juan.perez@ejemplo.com", "Asunto", "Hola", "archivo.pdf", PDF));

        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
        assertEquals("No hubo conexión con el servicio de correo.", error.getReason());
    }
}
