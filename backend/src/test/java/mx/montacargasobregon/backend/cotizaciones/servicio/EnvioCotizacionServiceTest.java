package mx.montacargasobregon.backend.cotizaciones.servicio;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import org.mockito.InOrder;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.comun.CorreoService;
import mx.montacargasobregon.backend.cotizaciones.dto.EnvioCorreoRequest;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.cotizaciones.modelo.EstadoCotizacion;
import mx.montacargasobregon.backend.cotizaciones.servicio.CotizacionPdfService.ArchivoPdf;

class EnvioCotizacionServiceTest {

    private static final Long ID = 4L;
    private static final byte[] CONTENIDO = "%PDF-1.4 prueba".getBytes(StandardCharsets.US_ASCII);
    private static final ArchivoPdf PDF = new ArchivoPdf("COT-0004.pdf", CONTENIDO);
    private static final EnvioCorreoRequest DATOS =
            new EnvioCorreoRequest("  juan.perez@ejemplo.com  ", " Cotización COT-0004 ", "Hola Juan.");

    private CotizacionService cotizaciones;
    private CotizacionPdfService pdf;
    private CorreoService correo;
    private EnvioCotizacionService envio;

    @BeforeEach
    void preparar() {
        cotizaciones = mock(CotizacionService.class);
        pdf = mock(CotizacionPdfService.class);
        correo = mock(CorreoService.class);
        when(pdf.generar(ID)).thenReturn(PDF);
        envio = new EnvioCotizacionService(cotizaciones, pdf, correo);
    }

    // La cotización que regresa cotizaciones.obtener(ID)
    private void cotizacion(EstadoCotizacion estado, boolean precioDefinido) {
        Cotizacion c = mock(Cotizacion.class);
        when(c.getEstado()).thenReturn(estado);
        when(c.isPrecioDefinido()).thenReturn(precioDefinido);
        when(cotizaciones.obtener(ID)).thenReturn(c);
    }

    @Test
    void unBorradorConPrecioSeEnviaYPasaAEnviada() {
        cotizacion(EstadoCotizacion.BORRADOR, true);

        envio.enviarPorCorreo(ID, DATOS);

        // Primero se valida, luego sale el correo y al final cambia el estado
        InOrder orden = inOrder(cotizaciones, correo);
        orden.verify(cotizaciones).validarCambioDeEstado(ID, EstadoCotizacion.ENVIADA);
        orden.verify(correo).enviarConPdf("juan.perez@ejemplo.com", "Cotización COT-0004", "Hola Juan.",
                "COT-0004.pdf", CONTENIDO);
        orden.verify(cotizaciones).cambiarEstado(ID, EstadoCotizacion.ENVIADA);
    }

    @Test
    void unaEnviadaSeReenviaSinCambiarElEstado() {
        cotizacion(EstadoCotizacion.ENVIADA, true);

        envio.enviarPorCorreo(ID, DATOS);

        verify(correo).enviarConPdf(any(), any(), any(), any(), any());
        verify(cotizaciones, never()).cambiarEstado(any(), any());
    }

    @ParameterizedTest
    @ValueSource(ints = { 502, 503 })
    void siElCorreoFallaNoCambiaElEstado(int codigo) {
        cotizacion(EstadoCotizacion.BORRADOR, true);
        doThrow(new ResponseStatusException(HttpStatus.valueOf(codigo), "Falló el correo"))
                .when(correo).enviarConPdf(any(), any(), any(), any(), any());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> envio.enviarPorCorreo(ID, DATOS));

        assertEquals(codigo, error.getStatusCode().value());
        verify(cotizaciones, never()).cambiarEstado(any(), any());
    }

    @ParameterizedTest
    @EnumSource(value = EstadoCotizacion.class, names = { "ACEPTADA", "RECHAZADA", "EN_AUTORIZACION" })
    void unEstadoQueNoSeEnviaResponde409SinMandarCorreo(EstadoCotizacion estado) {
        cotizacion(estado, true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> envio.enviarPorCorreo(ID, DATOS));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(pdf, never()).generar(anyLong());
        verify(correo, never()).enviarConPdf(any(), any(), any(), any(), any());
        verify(cotizaciones, never()).cambiarEstado(any(), any());
    }

    @Test
    void unBorradorSinPrecioResponde409SinMandarCorreo() {
        cotizacion(EstadoCotizacion.BORRADOR, false);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> envio.enviarPorCorreo(ID, DATOS));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(correo, never()).enviarConPdf(any(), any(), any(), any(), any());
        verify(cotizaciones, never()).cambiarEstado(any(), any());
    }

    @Test
    void siNoPasaLasReglasDeEnviadaNoMandaCorreo() {
        cotizacion(EstadoCotizacion.BORRADOR, true);
        doThrow(new ResponseStatusException(HttpStatus.CONFLICT, "El descuento necesita la autorización de gerencia"))
                .when(cotizaciones).validarCambioDeEstado(ID, EstadoCotizacion.ENVIADA);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> envio.enviarPorCorreo(ID, DATOS));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(correo, never()).enviarConPdf(any(), any(), any(), any(), any());
        verify(cotizaciones, never()).cambiarEstado(any(), any());
    }
}
