package mx.montacargasobregon.backend.reportes;

import java.time.LocalDate;
import java.util.List;

/**
 * Reporte de rentas (OHU-23): rentas con algún día dentro del periodo, por estado,
 * y las que empezaron cada mes del periodo (al menos los seis meses que terminan en el mes de "hasta").
 *
 * @param total       todas las rentas del periodo, de cualquier estado
 * @param finalizadas rentas cerradas
 * @param masRentado  el equipo que estuvo en más rentas (no canceladas) del periodo; null si no hubo rentas
 */
public record ReporteRentas(LocalDate desde, LocalDate hasta, int total, int programadas, int enCurso,
                            int finalizadas, int canceladas, EquipoMasRentado masRentado, List<PorMes> porMes) {

    /**
     * @param equipo    "Toyota 8FGU25"
     * @param empatados cuántos equipos más estuvieron en esa misma cantidad de rentas
     */
    public record EquipoMasRentado(String numeroUnidad, String equipo, int rentas, int empatados) {
    }

    /**
     * @param mes    "2026-10"
     * @param nombre "oct 2026"
     * @param rentas rentas no canceladas que empezaron ese mes
     */
    public record PorMes(String mes, String nombre, int rentas) {
    }
}
