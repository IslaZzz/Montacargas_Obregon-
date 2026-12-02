package mx.montacargasobregon.backend.rentas.historial;

/**
 * Panel "Resumen" del historial de rentas (OHU-22).
 *
 * @param mes         el mes consultado, como "2026-12"
 * @param enRenta     equipos que estuvieron rentados al menos un día del mes
 * @param disponibles equipos de la flotilla que no se rentaron en todo el mes
 */
public record ResumenMesResponse(String mes, int enRenta, int disponibles) {
}
