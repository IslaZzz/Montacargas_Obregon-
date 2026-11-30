package mx.montacargasobregon.backend.cartas.servicio;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.comun.CorreoService;

class CorreoCartaServiceTest {

    private static final byte[] PDF = "%PDF-1.4 prueba".getBytes(StandardCharsets.US_ASCII);

    private CorreoService correo;
    private CorreoCartaService carta;

    @BeforeEach
    void preparar() {
        correo = mock(CorreoService.class);
        carta = new CorreoCartaService(correo);
    }

    @Test
    void mandaLaCartaConSuAsuntoYSuCuerpo() {
        carta.enviar("juan.perez@ejemplo.com", "R-1042", "Hola Juan.", "Carta_responsiva_R-1042_v1.pdf", PDF);

        verify(correo).enviarConPdf(
                "juan.perez@ejemplo.com",
                "Carta responsiva de la renta R-1042 · Montacargas Obregón",
                "Hola Juan.\n\n" + CorreoCartaService.INSTRUCCIONES + "\n\nMontacargas Obregón",
                "Carta_responsiva_R-1042_v1.pdf",
                PDF);
    }

    @Test
    void elCuerpoLlevaElMensajeYLasInstrucciones() {
        assertEquals("Hola Juan.\n\n" + CorreoCartaService.INSTRUCCIONES + "\n\nMontacargas Obregón",
                CorreoCartaService.cuerpo("  Hola Juan.  "));
    }

    @Test
    void sinMensajeSoloVanLasInstrucciones() {
        assertEquals(CorreoCartaService.INSTRUCCIONES + "\n\nMontacargas Obregón",
                CorreoCartaService.cuerpo("   "));
    }

    @Test
    void siElCorreoFallaElErrorLlegaIgual() {
        doThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "No hubo conexión con el servicio de correo."))
                .when(correo).enviarConPdf(any(), any(), any(), any(), any());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> carta.enviar("juan.perez@ejemplo.com", "R-1042", "Hola", "carta.pdf", PDF));

        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
    }
}
