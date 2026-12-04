package mx.montacargasobregon.backend.cotizaciones.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import mx.montacargasobregon.backend.cotizaciones.modelo.EstadoSolicitud;
import mx.montacargasobregon.backend.cotizaciones.modelo.SolicitudCotizacion;

public interface SolicitudCotizacionRepository extends JpaRepository<SolicitudCotizacion, Long> {

    // Para el folio: el siguiente es este número más uno
    @Query("select coalesce(max(s.id), 0) from SolicitudCotizacion s")
    long ultimoId();

    List<SolicitudCotizacion> findAllByOrderByIdDesc();

    List<SolicitudCotizacion> findByEstadoOrderByIdDesc(EstadoSolicitud estado);

    long countByEstado(EstadoSolicitud estado);
}