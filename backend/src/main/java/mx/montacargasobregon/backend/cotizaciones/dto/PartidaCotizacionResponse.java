package mx.montacargasobregon.backend.cotizaciones.dto;

import java.math.BigDecimal;

import mx.montacargasobregon.backend.cotizaciones.modelo.EquipoCotizacion;

/**
 * Un equipo de la cotización con su precio.
 * equipoId: sirve para volver a elegirlo al corregir la cotización (HU-32).
 * enOtraCotizacionAceptada: el equipo está en el contrato Apartado de otra cotización, en las mismas fechas (HU-23).
 * bloqueado: otro contrato ya pagó su anticipo y apartó el equipo en las mismas fechas (SCRUM-113). Manda sobre
 * el aviso anterior: un equipo bloqueado no lo lleva.
 */
public record PartidaCotizacionResponse(Long id, Long equipoId, String unidad, String modelo,
                                        BigDecimal tarifaDia, BigDecimal importe,
                                        boolean enOtraCotizacionAceptada, boolean bloqueado) {

    public static PartidaCotizacionResponse toPartidaCotizacionResponse(EquipoCotizacion p,
                                                                        boolean enOtraCotizacionAceptada,
                                                                        boolean bloqueado) {
        return new PartidaCotizacionResponse(
                p.getId(),
                p.getEquipo().getId(),
                p.getEquipo().getNumeroUnidad(),
                p.getEquipo().getModelo().getNombre(),
                p.getTarifa(),
                p.getImporte(),
                enOtraCotizacionAceptada && !bloqueado,
                bloqueado);
    }
}
