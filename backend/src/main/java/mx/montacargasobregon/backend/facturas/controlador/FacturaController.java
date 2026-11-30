package mx.montacargasobregon.backend.facturas.controlador;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import mx.montacargasobregon.backend.facturas.dto.FacturasResponse;
import mx.montacargasobregon.backend.facturas.servicio.FacturaService;
import mx.montacargasobregon.backend.facturas.servicio.FacturaService.ArchivoFactura;
import mx.montacargasobregon.backend.facturas.servicio.FacturaService.ArchivoSubido;

/** Facturas de un contrato o de su renta (HU-25). */
@RestController
public class FacturaController {

    private final FacturaService servicio;

    public FacturaController(FacturaService servicio) {
        this.servicio = servicio;
    }

    /** GET /api/contratos/5/facturas: las facturas del contrato, de la más reciente a la más antigua. */
    @GetMapping("/api/contratos/{id}/facturas")
    public FacturasResponse deContrato(@PathVariable Long id) {
        return servicio.deContrato(id);
    }

    /**
     * POST /api/contratos/5/facturas (multipart): partes pdf, xml y para.
     * 400 si falta un archivo o no es PDF/XML; 502 o 503 si el correo falla (no se guarda nada).
     */
    @PostMapping(value = "/api/contratos/{id}/facturas", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public FacturasResponse adjuntarAContrato(@PathVariable Long id,
                                              @RequestParam(required = false) MultipartFile pdf,
                                              @RequestParam(required = false) MultipartFile xml,
                                              @RequestParam(required = false) String para) throws IOException {
        return servicio.adjuntarAContrato(id, subido(pdf), subido(xml), para);
    }

    /** GET /api/rentas/7/facturas: las del contrato de la renta. 404 si la renta no tiene contrato. */
    @GetMapping("/api/rentas/{rentaId}/facturas")
    public FacturasResponse deRenta(@PathVariable Long rentaId) {
        return servicio.deRenta(rentaId);
    }

    /** POST /api/rentas/7/facturas (multipart): igual que en el contrato; se liga al contrato de la renta. */
    @PostMapping(value = "/api/rentas/{rentaId}/facturas", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public FacturasResponse adjuntarARenta(@PathVariable Long rentaId,
                                           @RequestParam(required = false) MultipartFile pdf,
                                           @RequestParam(required = false) MultipartFile xml,
                                           @RequestParam(required = false) String para) throws IOException {
        return servicio.adjuntarARenta(rentaId, subido(pdf), subido(xml), para);
    }

    /** GET /api/facturas/3/pdf o /api/facturas/3/xml: el archivo para verlo; con ?descargar=true se descarga. */
    @GetMapping("/api/facturas/{id}/{tipo}")
    public ResponseEntity<byte[]> archivo(@PathVariable Long id, @PathVariable String tipo,
                                          @RequestParam(defaultValue = "false") boolean descargar) {
        ArchivoFactura archivo = servicio.archivo(id, tipo);
        ContentDisposition disposicion = (descargar ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(archivo.nombre(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicion.toString())
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(archivo.tipo()))
                .body(archivo.contenido());
    }

    private static ArchivoSubido subido(MultipartFile archivo) throws IOException {
        return archivo == null || archivo.isEmpty()
                ? null
                : new ArchivoSubido(archivo.getOriginalFilename(), archivo.getBytes());
    }
}