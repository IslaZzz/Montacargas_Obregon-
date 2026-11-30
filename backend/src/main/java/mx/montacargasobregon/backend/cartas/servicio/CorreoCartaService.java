package mx.montacargasobregon.backend.cartas.servicio;

import org.springframework.stereotype.Service;

import mx.montacargasobregon.backend.comun.CorreoService;

/**
 * Envía la carta responsiva por correo al cliente, con el PDF adjunto.
 * Arma el asunto y el cuerpo de la carta; el envío (cuenta MAIL_* del .env, 503 y 502) lo hace CorreoService.
 */
@Service
public class CorreoCartaService {

    /** Lo que se le pide al cliente al final del correo. */
    static final String INSTRUCCIONES = """
            Adjuntamos la carta responsiva de tu renta. Revísala, fírmala y respóndenos este correo \
            con la carta firmada.""";

    private final CorreoService correo;

    public CorreoCartaService(CorreoService correo) {
        this.correo = correo;
    }

    /**
     * Envía el correo. Si no se puede, CorreoService lanza 503 (correo sin configurar) o 502 (falló el servidor).
     *
     * @param mensaje lo que escribió el usuario; se agregan las instrucciones de firma al final
     */
    public void enviar(String para, String folio, String mensaje, String nombreArchivo, byte[] pdf) {
        correo.enviarConPdf(para,
                "Carta responsiva de la renta %s · Montacargas Obregón".formatted(folio),
                cuerpo(mensaje),
                nombreArchivo,
                pdf);
    }

    static String cuerpo(String mensaje) {
        String texto = mensaje == null ? "" : mensaje.strip();
        return (texto.isEmpty() ? "" : texto + "\n\n") + INSTRUCCIONES + "\n\nMontacargas Obregón";
    }
}