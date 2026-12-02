package mx.montacargasobregon.backend.equipos.historial;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Historial de un equipo (OHU-21): sus rentas, mantenimientos y daños, del más reciente al más antiguo.
 *
 * @param equipo   "Caterpillar P3000"
 * @param estado   estado con el que se muestra en Equipos (EN_RENTA, DISPONIBLE…), o BAJA
 * @param rentas   cuántos eventos de renta hay; igual con mantenimientos y danos
 */
public record HistorialEquipoResponse(Long id, String numeroUnidad, String equipo, String estado,
                                      int rentas, int mantenimientos, int danos, List<Evento> eventos) {

    /** Un evento del historial; según el tipo viene lleno solo uno de renta, mantenimiento o dano. */
    public record Evento(TipoEvento tipo, LocalDateTime fecha, EventoRenta renta,
                         EventoMantenimiento mantenimiento, EventoDano dano) {
    }

    public enum TipoEvento { RENTA, MANTENIMIENTO, DANO }

    /**
     * @param salida     resultado de la revisión de salida (SIN_NOVEDAD…); null si no se ha hecho
     * @param devolucion resultado de la revisión de devolución; null si no se ha hecho
     * @param entrego    operador que terminó la entrega; null si no ha terminado
     * @param recibio    operador que terminó la recolección; null si no ha terminado
     */
    public record EventoRenta(Long rentaId, String folio, String cliente, LocalDate fechaInicio,
                              LocalDate fechaFin, String estado, String salida, String devolucion,
                              String entrego, String recibio) {
    }

    /**
     * @param motivo      la falla reportada o el motivo del mantenimiento
     * @param trabajo     lo que hizo el mecánico en las tareas atendidas; null si todavía nada
     * @param revision    SALIDA o ENTRADA: la revisión que lo pidió y dejó el equipo en mantenimiento; null si no
     * @param rentaFolio  la renta de esa revisión; null si se reportó aparte
     * @param terminado   cuándo lo terminó el mecánico; null si no ha terminado
     */
    public record EventoMantenimiento(Long id, String tipo, String estado, String motivo, String trabajo,
                                      String mecanico, String reportadoPor, String revision, Long rentaId,
                                      String rentaFolio, LocalDateTime terminado) {
    }

    /**
     * @param origen    REVISION (revisión de devolución que no salió sin novedad) o COBRO (cobro por daños, HU17)
     * @param resultado en una revisión: CON_OBSERVACIONES o REQUIERE_MANTENIMIENTO
     * @param titulo    en un cobro: su concepto
     * @param detalle   en una revisión: lo que se encontró y las notas del mecánico
     * @param quien     mecánico que hizo la revisión o usuario que registró el cobro
     */
    public record EventoDano(String origen, String resultado, String titulo, String detalle, String quien,
                             Long rentaId, String rentaFolio) {
    }
}
