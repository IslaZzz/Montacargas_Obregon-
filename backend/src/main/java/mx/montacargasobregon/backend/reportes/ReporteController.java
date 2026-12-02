package mx.montacargasobregon.backend.reportes;

import java.time.LocalDate;
import java.time.ZoneId;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reportes de operación y ocupación (OHU-23). Solo gerencia: SeguridadConfig responde 403 al auxiliar.
 * Las fechas van como ?desde=2026-10-01&hasta=2026-10-31 (los dos días incluidos, máximo un año).
 */
@RestController
@RequestMapping("/api/reportes")
public class ReporteController {

    // La oficina está en Cd. Obregón: la fecha de generación se toma con su hora
    private static final ZoneId ZONA_HORARIA = ZoneId.of("America/Hermosillo");

    private final ReporteService servicio;
    private final ReportePdfService pdf;

    public ReporteController(ReporteService servicio, ReportePdfService pdf) {
        this.servicio = servicio;
        this.pdf = pdf;
    }

    /** GET /api/reportes/equipos?desde&hasta[&categoriaId]: equipos rentados contra inactivos. */
    @GetMapping("/equipos")
    public ReporteEquipos equipos(@RequestParam(required = false) String desde,
                                  @RequestParam(required = false) String hasta,
                                  @RequestParam(required = false) Long categoriaId) {
        return servicio.equipos(Periodo.de(desde, hasta), categoriaId);
    }

    /** GET /api/reportes/equipos/pdf?desde&hasta[&categoriaId][&descargar=true]: el mismo reporte en PDF. */
    @GetMapping(value = "/equipos/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> equiposPdf(@RequestParam(required = false) String desde,
                                             @RequestParam(required = false) String hasta,
                                             @RequestParam(required = false) Long categoriaId,
                                             @RequestParam(defaultValue = "false") boolean descargar) {
        Periodo periodo = Periodo.de(desde, hasta);
        byte[] contenido = pdf.equipos(servicio.equipos(periodo, categoriaId), periodo, hoy());
        return archivo(contenido, "Reporte_Equipos_" + periodo.paraArchivo() + ".pdf", descargar);
    }

    /** GET /api/reportes/rentas?desde&hasta: rentas del periodo por estado y por mes. */
    @GetMapping("/rentas")
    public ReporteRentas rentas(@RequestParam(required = false) String desde,
                                @RequestParam(required = false) String hasta) {
        return servicio.rentas(Periodo.de(desde, hasta));
    }

    /** GET /api/reportes/rentas/pdf?desde&hasta[&descargar=true]: el mismo reporte en PDF. */
    @GetMapping(value = "/rentas/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> rentasPdf(@RequestParam(required = false) String desde,
                                            @RequestParam(required = false) String hasta,
                                            @RequestParam(defaultValue = "false") boolean descargar) {
        Periodo periodo = Periodo.de(desde, hasta);
        byte[] contenido = pdf.rentas(servicio.rentas(periodo), periodo, hoy());
        return archivo(contenido, "Reporte_Rentas_" + periodo.paraArchivo() + ".pdf", descargar);
    }

    private static LocalDate hoy() {
        return LocalDate.now(ZONA_HORARIA);
    }

    // Sin caché: los datos cambian y el visor no debe mostrar un reporte viejo
    private static ResponseEntity<byte[]> archivo(byte[] contenido, String nombre, boolean descargar) {
        ContentDisposition disposicion = (descargar ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(nombre)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicion.toString())
                .cacheControl(CacheControl.noStore())
                .body(contenido);
    }
}
