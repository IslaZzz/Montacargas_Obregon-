package mx.montacargasobregon.backend.facturas.dto;

import java.time.LocalDateTime;

/** Un renglón del bloque «Facturas»: sin los archivos, que se descargan aparte. */
public record FacturaResponse(
        Long id,
        String nombrePdf,
        String nombreXml,
        LocalDateTime fecha,
        String enviadaA) {
}