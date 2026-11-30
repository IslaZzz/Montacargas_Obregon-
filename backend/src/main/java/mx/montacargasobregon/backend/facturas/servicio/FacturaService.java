package mx.montacargasobregon.backend.facturas.servicio;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.comun.CorreoService;
import mx.montacargasobregon.backend.comun.CorreoService.Adjunto;
import mx.montacargasobregon.backend.contratos.modelo.Contrato;
import mx.montacargasobregon.backend.contratos.modelo.EstadoContrato;
import mx.montacargasobregon.backend.contratos.repositorio.ContratoRepository;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.facturas.dto.FacturasResponse;
import mx.montacargasobregon.backend.facturas.modelo.Factura;
import mx.montacargasobregon.backend.facturas.repositorio.FacturaRepository;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.rentas.repositorio.RentaRepository;

/**
 * Facturas de un contrato o de su renta (HU-25): listarlas, adjuntar el PDF y el XML y enviarlos
 * al correo indicado. El sistema no genera ni timbra facturas: solo guarda y envía los archivos.
 */
@Service
public class FacturaService {

    /** Un archivo que se subió: su nombre original y su contenido. */
    public record ArchivoSubido(String nombre, byte[] contenido) {
    }

    /** Un archivo de la factura para verlo o descargarlo. */
    public record ArchivoFactura(String nombre, String tipo, byte[] contenido) {
    }

    /** Lo más que puede pesar cada archivo (igual que spring.servlet.multipart.max-file-size). */
    static final long MAXIMO_ARCHIVO = 10L * 1024 * 1024;

    static final String FALTAN_ARCHIVOS = "Adjunta el PDF y el XML de la factura";

    private static final Pattern CORREO = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final FacturaRepository facturas;
    private final ContratoRepository contratos;
    private final RentaRepository rentas;
    private final CorreoService correo;

    public FacturaService(FacturaRepository facturas, ContratoRepository contratos, RentaRepository rentas,
                          CorreoService correo) {
        this.facturas = facturas;
        this.contratos = contratos;
        this.rentas = rentas;
        this.correo = correo;
    }

    @Transactional(readOnly = true)
    public FacturasResponse deContrato(Long contratoId) {
        return respuesta(contrato(contratoId));
    }

    @Transactional(readOnly = true)
    public FacturasResponse deRenta(Long rentaId) {
        return respuesta(contratoDeRenta(rentaId));
    }

    @Transactional
    public FacturasResponse adjuntarAContrato(Long contratoId, ArchivoSubido pdf, ArchivoSubido xml, String para) {
        return adjuntar(contrato(contratoId), pdf, xml, para);
    }

    @Transactional
    public FacturasResponse adjuntarARenta(Long rentaId, ArchivoSubido pdf, ArchivoSubido xml, String para) {
        return adjuntar(contratoDeRenta(rentaId), pdf, xml, para);
    }

    /** El PDF o el XML de una factura; 404 si no existe. */
    @Transactional(readOnly = true)
    public ArchivoFactura archivo(Long facturaId, String tipo) {
        Factura f = facturas.findById(facturaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe la factura."));
        return switch (tipo) {
            case "pdf" -> new ArchivoFactura(f.getNombrePdf(), "application/pdf", f.getPdf());
            case "xml" -> new ArchivoFactura(f.getNombreXml(), "application/xml", f.getXml());
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe ese archivo.");
        };
    }

    /**
     * Guarda la factura ligada al contrato y la envía al correo indicado (HU-25).
     * Primero se valida todo; se guarda y se envía en la misma transacción: si el correo falla (502 o 503),
     * la excepción deshace lo guardado.
     */
    private FacturasResponse adjuntar(Contrato contrato, ArchivoSubido pdf, ArchivoSubido xml, String para) {
        if (contrato.getEstado() == EstadoContrato.APARTADO_VENCIDO || contrato.getEstado() == EstadoContrato.CANCELADO) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este contrato ya no acepta facturas.");
        }
        validarArchivos(pdf, xml);
        String destino = validarCorreo(para);

        String nombrePdf = nombreLimpio(pdf.nombre());
        String nombreXml = nombreLimpio(xml.nombre());
        facturas.save(new Factura(contrato, nombrePdf, pdf.contenido(), nombreXml, xml.contenido(),
                destino, LocalDateTime.now(Cotizacion.ZONA_HORARIA)));

        correo.enviar(destino, asunto(contrato, nombrePdf), mensaje(contrato, nombrePdf), List.of(
                new Adjunto(nombrePdf, "application/pdf", pdf.contenido()),
                new Adjunto(nombreXml, "application/xml", xml.contenido())));

        return respuesta(contrato);
    }

    // HU-25, criterios 2 y 3: los dos archivos son obligatorios y solo PDF y XML, de hasta 10 MB cada uno
    static void validarArchivos(ArchivoSubido pdf, ArchivoSubido xml) {
        if (pdf == null || xml == null || !esPdf(pdf) || !esXml(xml)) {
            throw invalido(FALTAN_ARCHIVOS);
        }
        if (pdf.contenido().length > MAXIMO_ARCHIVO || xml.contenido().length > MAXIMO_ARCHIVO) {
            throw invalido("Cada archivo puede pesar hasta 10 MB.");
        }
    }

    // Por la extensión y por el contenido: empieza con %PDF
    static boolean esPdf(ArchivoSubido a) {
        byte[] c = a.contenido();
        return terminaEn(a.nombre(), ".pdf")
                && c.length >= 4 && c[0] == '%' && c[1] == 'P' && c[2] == 'D' && c[3] == 'F';
    }

    // Por la extensión y por el contenido: lo primero (sin espacios ni BOM) es "<"
    static boolean esXml(ArchivoSubido a) {
        byte[] c = a.contenido();
        if (!terminaEn(a.nombre(), ".xml")) {
            return false;
        }
        int i = 0;
        if (c.length >= 3 && (c[0] & 0xFF) == 0xEF && (c[1] & 0xFF) == 0xBB && (c[2] & 0xFF) == 0xBF) {
            i = 3; // BOM de UTF-8
        }
        while (i < c.length && Character.isWhitespace(c[i])) {
            i++;
        }
        return i < c.length && c[i] == '<';
    }

    private static boolean terminaEn(String nombre, String extension) {
        return nombre != null && nombre.toLowerCase(Locale.ROOT).endsWith(extension);
    }

    private static String validarCorreo(String para) {
        String destino = para == null ? "" : para.strip();
        if (destino.isEmpty()) {
            throw invalido("Captura un correo");
        }
        if (destino.length() > 150 || !CORREO.matcher(destino).matches()) {
            throw invalido("Escribe un correo válido");
        }
        return destino;
    }

    // Sin carpetas ("C:\facturas\F-001.pdf" -> "F-001.pdf") y de 150 caracteres como máximo
    static String nombreLimpio(String original) {
        String nombre = original == null ? "" : original;
        nombre = nombre.substring(Math.max(nombre.lastIndexOf('/'), nombre.lastIndexOf('\\')) + 1).strip();
        return nombre.length() > 150 ? nombre.substring(nombre.length() - 150) : nombre;
    }

    private static String sinExtension(String nombre) {
        int punto = nombre.lastIndexOf('.');
        return punto > 0 ? nombre.substring(0, punto) : nombre;
    }

    static String asunto(Contrato k, String nombrePdf) {
        return "Factura %s · Contrato %s · Montacargas Obregón".formatted(sinExtension(nombrePdf), k.getFolio());
    }

    private static String mensaje(Contrato k, String nombrePdf) {
        String nombre = k.getCotizacion().getCliente().getNombre();
        String saludo = nombre == null || nombre.isBlank() ? "Hola" : "Hola " + nombre.strip();
        return """
                %s,

                Te enviamos la factura %s del contrato %s. Adjuntamos el PDF y el XML.

                Cualquier duda, con gusto te ayudamos.

                Montacargas Obregón""".formatted(saludo, sinExtension(nombrePdf), k.getFolio());
    }

    private FacturasResponse respuesta(Contrato k) {
        Cliente c = k.getCotizacion().getCliente();
        String cliente = c.getEmpresa() != null && !c.getEmpresa().isBlank()
                ? c.getEmpresa()
                : (c.getNombre() + " " + c.getApellidoPaterno()).strip();
        // Un Apartado vencido o un contrato Cancelado (HU-26) ya no aceptan facturas
        boolean puedeAdjuntar = k.getEstado() != EstadoContrato.APARTADO_VENCIDO
                && k.getEstado() != EstadoContrato.CANCELADO;
        return new FacturasResponse(k.getId(), k.getFolio(), cliente, c.getCorreo(),
                puedeAdjuntar, facturas.resumenDeContrato(k.getId()));
    }

    private Contrato contrato(Long id) {
        return contratos.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contrato no encontrado"));
    }

    // La renta nace del contrato al pagar el anticipo; una renta de Operativo sin cotización no tiene contrato
    private Contrato contratoDeRenta(Long rentaId) {
        Renta renta = rentas.findById(rentaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe la renta."));
        if (renta.getCotizacion() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Esta renta no tiene contrato.");
        }
        return contratos.findByCotizacionId(renta.getCotizacion().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Esta renta no tiene contrato."));
    }

    private static ResponseStatusException invalido(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}