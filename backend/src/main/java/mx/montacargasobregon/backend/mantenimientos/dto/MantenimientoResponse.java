package mx.montacargasobregon.backend.mantenimientos.dto;

import java.time.LocalDateTime;
import java.util.List;

import mx.montacargasobregon.backend.comun.Persona;
import mx.montacargasobregon.backend.equipos.modelo.Modelo;
import mx.montacargasobregon.backend.mantenimientos.modelo.Mantenimiento;

/**
 * Mantenimiento DTO de respuesta: lo que muestra cada fila de la tabla.
 * Trae sus tareas en solo lectura y si el mecánico avisó que no pudo completar alguna (F-37 y F-57).
 */
public record MantenimientoResponse(
        Long id,
        String numeroUnidad,
        String descripcionEquipo, // Por ejemplo,"Montacargas Toyota 8FGU25"
        String tipo,
        String descripcionFalla,
        String reportadoPor,
        LocalDateTime fechaReporte,
        LocalDateTime fechaLimite,
        String folioRenta, // Siempre null por ahora: se llenará cuando exista Renta
        Long mecanicoId,
        String mecanicoNombre,
        String estado,
        boolean avisoMecanico, // Alguna tarea tiene un aviso del mecánico sin resolver
        List<TareaOficina> tareas) {

    /** Una tarea vista desde la oficina. incidencia es el mensaje del mecánico, si avisó que no pudo. */
    public record TareaOficina(String titulo, String hallazgo, String origen, String estado, String incidencia) {
    }

    public static MantenimientoResponse toMantenimientoResponse(Mantenimiento m) {
        Modelo modelo = m.getEquipo().getModelo();
        return new MantenimientoResponse(
                m.getId(),
                m.getEquipo().getNumeroUnidad(),
                modelo.getCategoria().getNombre() + " " + modelo.getMarca() + " " + modelo.getNombre(),
                m.getTipo().name(),
                m.getDescripcionFalla(),
                nombreCorto(m.getReportadoPor()),
                m.getFechaReporte(),
                m.getFechaLimite(),
                m.getRevision() != null
                        ? m.getRevision().getEquipoRenta().getRenta().getFolio()
                        : null,
                m.getMecanico() != null ? m.getMecanico().getId() : null,
                nombreCorto(m.getMecanico()),
                m.getEstado().name(),
                m.getTareas().stream().anyMatch(t -> t.getIncidencia() != null),
                m.getTareas().stream()
                        .map(t -> new TareaOficina(t.getTitulo(), t.getHallazgo(), t.getOrigen().name(),
                                t.getEstado().name(), t.getIncidencia()))
                        .toList());
    }

    // "Rafael Amaya": sin apellido materno para que quepa en la tabla
    static String nombreCorto(Persona p) {
        return p == null ? null : p.getNombres() + " " + p.getApellidoPaterno();
    }
}