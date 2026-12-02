package mx.montacargasobregon.backend.cotizaciones.dto;

import java.time.LocalDateTime;
import java.util.List;

import mx.montacargasobregon.backend.cotizaciones.modelo.SolicitudCotizacion;

public record SolicitudResponse(
        Long id,
        String folio,
        String estado,
        String nombre,
        String apellidoPaterno,
        String apellidoMaterno,
        String empresa,
        String telefono,
        String correo,
        Direccion direccionEntrega,
        List<Equipo> equipos,
        LocalDateTime fechaHoraEntrega,
        LocalDateTime fechaHoraRecoleccion,
        String motivoDescarte,
        Long cotizacionId,
        String cotizacionFolio) {

    public record Equipo(Long categoriaId, String categoria, int cantidad) {
    }

    public record Direccion(String calle, String numero, String colonia, String ciudad, String estado,
            String codigoPostal) {
    }

    public static SolicitudResponse de(SolicitudCotizacion s) {
        List<Equipo> equipos = s.getEquipos().stream()
                .map(e -> new Equipo(e.getCategoria().getId(), e.getCategoria().getNombre(), e.getCantidad()))
                .toList();
        var d = s.getDireccionEntrega();
        Direccion direccion = new Direccion(d.getCalle(), d.getNumero(), d.getColonia(), d.getCiudad(),
                d.getEstado(), d.getCodigoPostal());
        var cotizacion = s.getCotizacion();
        return new SolicitudResponse(s.getId(), s.getFolio(), s.getEstado().name(), s.getNombre(),
                s.getApellidoPaterno(), s.getApellidoMaterno(),
                s.getEmpresa(), s.getTelefono(), s.getCorreo(), direccion, equipos,
                s.getFechaHoraEntrega(), s.getFechaHoraRecoleccion(),
                s.getMotivoDescarte() == null ? null : s.getMotivoDescarte().name(),
                cotizacion == null ? null : cotizacion.getId(),
                cotizacion == null ? null : cotizacion.getFolio());
    }
}