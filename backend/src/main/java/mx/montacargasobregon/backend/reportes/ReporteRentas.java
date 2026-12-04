package mx.montacargasobregon.backend.reportes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Reporte de rentas (OHU-23): rentas con algún día dentro del periodo, por estado, las ganancias,
 * y las que empezaron cada mes del periodo (al menos los seis meses que terminan en el mes de "hasta").
 *
 * @param total       todas las rentas del periodo, de cualquier estado
 * @param finalizadas rentas cerradas
 * @param masRentado  el equipo que estuvo en más rentas (no canceladas) del periodo; null si no hubo rentas
 * @param ganancias   lo cobrado en el periodo (criterio 7)
 */
public record ReporteRentas(LocalDate desde, LocalDate hasta, int total, int programadas, int enCurso,
                            int finalizadas, int canceladas, EquipoMasRentado masRentado, Ganancias ganancias,
                            List<PorMes> porMes) {

    /**
     * Lo que entró en el periodo, con IVA.
     *
     * @param pagos  pagos de contratos con fecha dentro del periodo (anticipos y demás)
     * @param cobros cobros por daños o reparaciones con fecha dentro del periodo (HU17)
     */
    public record Ganancias(BigDecimal pagos, BigDecimal cobros) {
        public BigDecimal total() {
            return pagos.add(cobros);
        }
    }

    /**
     * @param equipo    "Toyota 8FGU25"
     * @param empatados cuántos equipos más estuvieron en esa misma cantidad de rentas
     */
    public record EquipoMasRentado(String numeroUnidad, String equipo, int rentas, int empatados) {
    }

    /**
     * @param mes       "2026-10"
     * @param nombre    "oct 2026"
     * @param rentas    rentas no canceladas que empezaron ese mes
     * @param enPeriodo el mes es parte del periodo del reporte; los demás son contexto para comparar
     */
    public record PorMes(String mes, String nombre, int rentas, boolean enPeriodo) {
    }
}