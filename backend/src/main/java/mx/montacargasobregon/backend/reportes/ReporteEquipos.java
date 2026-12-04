package mx.montacargasobregon.backend.reportes;

import java.time.LocalDate;
import java.util.List;

/**
 * Reporte de equipos (OHU-23): cuántos se rentaron contra cuántos se quedaron inactivos en el periodo.
 * Cada equipo cuenta en una sola fila: rentado, en mantenimiento, fuera de servicio o disponible (en ese orden).
 *
 * @param categoria       nombre de la categoría filtrada, o null si son todas
 * @param total           equipos que entran al reporte: la flotilla más los rentados que ya se dieron de baja
 * @param rentados        estuvieron en una renta al menos un día del periodo
 * @param inactivos       no se rentaron: disponibles + en mantenimiento + fuera de servicio
 * @param disponibles     no se rentaron y podían rentarse
 * @param enMantenimiento no se rentaron y tuvieron un mantenimiento abierto en el periodo
 * @param fueraDeServicio no se rentaron y hoy están fuera de servicio
 * @param ocupacion       porcentaje de equipos rentados, redondeado
 * @param categorias      categorías ordenadas de la más rentada a la menos
 */
public record ReporteEquipos(LocalDate desde, LocalDate hasta, String categoria, int total, int rentados,
                             int inactivos, int disponibles, int enMantenimiento, int fueraDeServicio, int ocupacion,
                             List<PorCategoria> categorias) {

    /** Equipos rentados de una categoría, contra los que tiene. */
    public record PorCategoria(String categoria, int rentados, int total, int ocupacion) {
    }

    /** Porcentaje redondeado; 0 si no hay equipos. */
    static int porcentaje(int parte, int total) {
        return total == 0 ? 0 : Math.round(parte * 100f / total);
    }
}
