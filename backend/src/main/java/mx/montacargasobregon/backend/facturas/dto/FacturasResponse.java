package mx.montacargasobregon.backend.facturas.dto;

import java.util.List;

/**
 * El bloque «Facturas» de un contrato o de su renta (HU-25): las facturas de la más reciente
 * a la más antigua y el correo del cliente para precargar el diálogo.
 */
public record FacturasResponse(
        Long contratoId,
        String contratoFolio,
        String cliente, // Empresa, o el nombre si no tiene empresa
        String correoCliente,
        boolean puedeAdjuntar, // Un Apartado vencido ya no acepta facturas
        List<FacturaResponse> facturas) {
}