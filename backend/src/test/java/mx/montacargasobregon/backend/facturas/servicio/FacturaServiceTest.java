package mx.montacargasobregon.backend.facturas.servicio;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import org.mockito.InOrder;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.comun.CorreoService;
import mx.montacargasobregon.backend.comun.CorreoService.Adjunto;
import mx.montacargasobregon.backend.contratos.modelo.Contrato;
import mx.montacargasobregon.backend.contratos.modelo.EstadoContrato;
import mx.montacargasobregon.backend.contratos.repositorio.ContratoRepository;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.facturas.dto.FacturaResponse;
import mx.montacargasobregon.backend.facturas.dto.FacturasResponse;
import mx.montacargasobregon.backend.facturas.modelo.Factura;
import mx.montacargasobregon.backend.facturas.repositorio.FacturaRepository;
import mx.montacargasobregon.backend.facturas.servicio.FacturaService.ArchivoFactura;
import mx.montacargasobregon.backend.facturas.servicio.FacturaService.ArchivoSubido;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.rentas.repositorio.RentaRepository;

class FacturaServiceTest {

    private static final Long CONTRATO_ID = 5L;
    private static final byte[] CONTENIDO_PDF = "%PDF-1.4 factura".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] CONTENIDO_XML =
            "\uFEFF  <?xml version=\"1.0\"?><cfdi:Comprobante/>".getBytes(StandardCharsets.UTF_8);
    private static final ArchivoSubido PDF = new ArchivoSubido("C:\\facturas\\F-001.pdf", CONTENIDO_PDF);
    private static final ArchivoSubido XML = new ArchivoSubido("F-001.xml", CONTENIDO_XML);

    private FacturaRepository facturas;
    private ContratoRepository contratos;
    private RentaRepository rentas;
    private CorreoService correo;
    private FacturaService servicio;
    private Contrato contrato;

    @BeforeEach
    void preparar() {
        facturas = mock(FacturaRepository.class);
        contratos = mock(ContratoRepository.class);
        rentas = mock(RentaRepository.class);
        correo = mock(CorreoService.class);
        servicio = new FacturaService(facturas, contratos, rentas, correo);

        contrato = contrato(EstadoContrato.CONTRATADO);
        when(contratos.findById(CONTRATO_ID)).thenReturn(Optional.of(contrato));
    }

    // Contrato CON-0005 de Juan Pérez (Constructora Yaqui), con correo registrado
    private Contrato contrato(EstadoContrato estado) {
        Cliente cliente = mock(Cliente.class);
        when(cliente.getNombre()).thenReturn("Juan");
        when(cliente.getApellidoPaterno()).thenReturn("Pérez");
        when(cliente.getEmpresa()).thenReturn("Constructora Yaqui");
        when(cliente.getCorreo()).thenReturn("juan.perez@constructorayaqui.mx");

        Cotizacion cotizacion = mock(Cotizacion.class);
        when(cotizacion.getId()).thenReturn(10L);
        when(cotizacion.getCliente()).thenReturn(cliente);

        Contrato k = mock(Contrato.class);
        when(k.getId()).thenReturn(CONTRATO_ID);
        when(k.getFolio()).thenReturn("CON-0005");
        when(k.getEstado()).thenReturn(estado);
        when(k.getCotizacion()).thenReturn(cotizacion);
        return k;
    }

    private void verificaQueNoSeGuardoNiSeEnvio() {
        verify(facturas, never()).save(any());
        verify(correo, never()).enviar(anyString(), anyString(), anyString(), anyList());
    }

    @Test
    @SuppressWarnings("unchecked")
    void guardaLaFacturaYLaEnviaConElPdfYElXml() {
        List<FacturaResponse> lista = List.of(
                new FacturaResponse(1L, "F-001.pdf", "F-001.xml", LocalDateTime.now(), "compras@constructorayaqui.mx"));
        when(facturas.resumenDeContrato(CONTRATO_ID)).thenReturn(lista);

        FacturasResponse respuesta =
                servicio.adjuntarAContrato(CONTRATO_ID, PDF, XML, "  compras@constructorayaqui.mx ");

        // Primero se guarda y después se envía, en la misma transacción
        InOrder orden = inOrder(facturas, correo);
        ArgumentCaptor<Factura> guardada = ArgumentCaptor.forClass(Factura.class);
        orden.verify(facturas).save(guardada.capture());
        ArgumentCaptor<List<Adjunto>> adjuntos = ArgumentCaptor.forClass(List.class);
        orden.verify(correo).enviar(eq("compras@constructorayaqui.mx"),
                eq("Factura F-001 · Contrato CON-0005 · Montacargas Obregón"), anyString(), adjuntos.capture());

        Factura f = guardada.getValue();
        assertSame(contrato, f.getContrato());
        assertEquals("F-001.pdf", f.getNombrePdf()); // Sin la carpeta
        assertEquals("F-001.xml", f.getNombreXml());
        assertEquals("compras@constructorayaqui.mx", f.getCorreoEnvio()); // TC-25-07: el correo escrito

        assertEquals(2, adjuntos.getValue().size());
        assertEquals("F-001.pdf", adjuntos.getValue().get(0).nombre());
        assertEquals("application/pdf", adjuntos.getValue().get(0).tipo());
        assertEquals("F-001.xml", adjuntos.getValue().get(1).nombre());
        assertEquals("application/xml", adjuntos.getValue().get(1).tipo());

        assertEquals(lista, respuesta.facturas());
        assertEquals("CON-0005", respuesta.contratoFolio());
        assertEquals("Constructora Yaqui", respuesta.cliente());
        assertEquals("juan.perez@constructorayaqui.mx", respuesta.correoCliente());
        assertTrue(respuesta.puedeAdjuntar());
    }

    @Test
    void sinXmlResponde400YNoGuarda() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.adjuntarAContrato(CONTRATO_ID, PDF, null, "juan.perez@constructorayaqui.mx"));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals(FacturaService.FALTAN_ARCHIVOS, error.getReason());
        verificaQueNoSeGuardoNiSeEnvio();
    }

    @Test
    void conUnDocxEnLugarDelXmlResponde400YNoGuarda() {
        ArchivoSubido docx = new ArchivoSubido("F-001.docx", "PK\u0003\u0004".getBytes(StandardCharsets.ISO_8859_1));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.adjuntarAContrato(CONTRATO_ID, PDF, docx, "juan.perez@constructorayaqui.mx"));

        assertEquals(FacturaService.FALTAN_ARCHIVOS, error.getReason());
        verificaQueNoSeGuardoNiSeEnvio();
    }

    @Test
    void unArchivoQueSoloTieneLaExtensionPdfNoPasa() {
        ArchivoSubido falso = new ArchivoSubido("F-001.pdf", "no es un pdf".getBytes(StandardCharsets.US_ASCII));

        assertFalse(FacturaService.esPdf(falso));
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.adjuntarAContrato(CONTRATO_ID, falso, XML, "juan.perez@constructorayaqui.mx"));
        assertEquals(FacturaService.FALTAN_ARCHIVOS, error.getReason());
    }

    @Test
    void unArchivoDeMasDe10MbResponde400YNoGuarda() {
        byte[] grande = new byte[(int) FacturaService.MAXIMO_ARCHIVO + 1];
        System.arraycopy(CONTENIDO_PDF, 0, grande, 0, CONTENIDO_PDF.length);
        ArchivoSubido pesado = new ArchivoSubido("F-001.pdf", grande);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.adjuntarAContrato(CONTRATO_ID, pesado, XML, "juan.perez@constructorayaqui.mx"));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals("Cada archivo puede pesar hasta 10 MB.", error.getReason());
        verificaQueNoSeGuardoNiSeEnvio();
    }

    @Test
    void sinCorreoResponde400YNoGuarda() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.adjuntarAContrato(CONTRATO_ID, PDF, XML, "  "));

        assertEquals("Captura un correo", error.getReason());
        verificaQueNoSeGuardoNiSeEnvio();
    }

    @Test
    void conUnCorreoMalEscritoResponde400YNoGuarda() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.adjuntarAContrato(CONTRATO_ID, PDF, XML, "juan.perez@"));

        assertEquals("Escribe un correo válido", error.getReason());
        verificaQueNoSeGuardoNiSeEnvio();
    }

    @Test
    void unApartadoVencidoNoAceptaFacturas() {
        Contrato vencido = contrato(EstadoContrato.APARTADO_VENCIDO);
        when(contratos.findById(6L)).thenReturn(Optional.of(vencido));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.adjuntarAContrato(6L, PDF, XML, "juan.perez@constructorayaqui.mx"));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verificaQueNoSeGuardoNiSeEnvio();
        assertFalse(servicio.deContrato(6L).puedeAdjuntar());
    }

    @Test
    void unContratoCanceladoNoAceptaFacturas() {
        Contrato cancelado = contrato(EstadoContrato.CANCELADO);
        when(contratos.findById(7L)).thenReturn(Optional.of(cancelado));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.adjuntarAContrato(7L, PDF, XML, "juan.perez@constructorayaqui.mx"));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals("Este contrato ya no acepta facturas.", error.getReason());
        verificaQueNoSeGuardoNiSeEnvio();
        assertFalse(servicio.deContrato(7L).puedeAdjuntar());
    }

    @Test
    void siElCorreoFallaElErrorLlegaIgual() {
        doThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "No hubo conexión con el servicio de correo."))
                .when(correo).enviar(anyString(), anyString(), anyString(), anyList());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.adjuntarAContrato(CONTRATO_ID, PDF, XML, "juan.perez@constructorayaqui.mx"));

        // Con @Transactional, esta excepción deshace lo que se guardó
        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
    }

    @Test
    void desdeLaRentaSeUsaElContratoDeSuCotizacion() {
        Renta renta = mock(Renta.class);
        Cotizacion cotizacion = contrato.getCotizacion();
        when(renta.getCotizacion()).thenReturn(cotizacion);
        when(rentas.findById(7L)).thenReturn(Optional.of(renta));
        when(contratos.findByCotizacionId(10L)).thenReturn(Optional.of(contrato));

        FacturasResponse respuesta = servicio.deRenta(7L);

        assertEquals(CONTRATO_ID, respuesta.contratoId());
        verify(facturas).resumenDeContrato(CONTRATO_ID);
    }

    @Test
    void unaRentaSinContratoResponde404() {
        Renta renta = mock(Renta.class);
        when(renta.getCotizacion()).thenReturn(null);
        when(rentas.findById(8L)).thenReturn(Optional.of(renta));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.deRenta(8L));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void regresaElPdfYElXmlDeUnaFactura() {
        Factura f = new Factura(contrato, "F-001.pdf", CONTENIDO_PDF, "F-001.xml", CONTENIDO_XML,
                "juan.perez@constructorayaqui.mx", LocalDateTime.now());
        when(facturas.findById(3L)).thenReturn(Optional.of(f));

        ArchivoFactura pdf = servicio.archivo(3L, "pdf");
        ArchivoFactura xml = servicio.archivo(3L, "xml");

        assertEquals("application/pdf", pdf.tipo());
        assertArrayEquals(CONTENIDO_PDF, pdf.contenido());
        assertEquals("application/xml", xml.tipo());
        assertEquals("F-001.xml", xml.nombre());
        assertThrows(ResponseStatusException.class, () -> servicio.archivo(3L, "docx"));
    }
}