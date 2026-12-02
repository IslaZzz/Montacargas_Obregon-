package mx.montacargasobregon.backend.cotizaciones.dto;

import java.time.LocalDateTime;
import java.util.List;

import mx.montacargasobregon.backend.cotizaciones.modelo.EstadoSolicitud;
import mx.montacargasobregon.backend.cotizaciones.modelo.SolicitudCotizacion;

public record SolicitudResumenResponse(
        Long id,
        String folio,
        String nombre,
        String empresa,
        LocalDateTime fechaHoraEntrega,
        LocalDateTime fechaHoraRecoleccion,
        List<Equipo> equipos,
        EstadoSolicitud estado) {

    public record Equipo(String categoria, int cantidad) {
    }

    public static SolicitudResumenResponse de(SolicitudCotizacion s) {
        return new SolicitudResumenResponse(
                s.getId(), s.getFolio(), s.getNombreCompleto(), s.getEmpresa(),
                s.getFechaHoraEntrega(), s.getFechaHoraRecoleccion(),
                s.getEquipos().stream()
                        .map(e -> new Equipo(e.getCategoria().getNombre(), e.getCantidad()))
                        .toList(),
                s.getEstado());
    }
}