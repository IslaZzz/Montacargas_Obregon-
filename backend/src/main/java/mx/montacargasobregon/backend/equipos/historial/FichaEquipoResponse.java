package mx.montacargasobregon.backend.equipos.historial;

import java.time.LocalDate;
import java.util.List;

import mx.montacargasobregon.backend.equipos.dto.EspecificacionResponse;

/**
 * Ficha de un equipo (OHU-21): sus datos, las especificaciones de su modelo y la renta en la que está.
 *
 * @param estado      estado con el que se muestra en Equipos (EN_RENTA, DISPONIBLE…), o BAJA
 * @param rentaActual null si no está en una renta
 */
public record FichaEquipoResponse(Long id, String numeroUnidad, String numeroSerie, Integer anioCompra,
                                  String categoria, String marca, String modelo, String estado,
                                  List<String> etiquetas, List<EspecificacionResponse> especificaciones,
                                  RentaActual rentaActual) {

    public record RentaActual(Long id, String folio, String cliente, LocalDate fechaInicio, LocalDate fechaFin) {
    }
}
