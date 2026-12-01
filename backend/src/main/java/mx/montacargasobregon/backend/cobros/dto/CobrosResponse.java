package mx.montacargasobregon.backend.cobros.dto;

import java.util.List;

import mx.montacargasobregon.backend.rentas.modelo.EstadoRenta;

/** Cobros por daños o reparaciones asociados a una renta (HU17). */
public record CobrosResponse(
        Long rentaId,
        String folio,
        String cliente,
        EstadoRenta estadoRenta,
        List<CobroResponse> cobros) {
}
