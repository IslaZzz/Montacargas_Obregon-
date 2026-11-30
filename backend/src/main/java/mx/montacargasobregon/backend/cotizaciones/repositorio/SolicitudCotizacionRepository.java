package mx.montacargasobregon.backend.cotizaciones.repositorio;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import mx.montacargasobregon.backend.cotizaciones.modelo.SolicitudCotizacion;

public interface SolicitudCotizacionRepository extends JpaRepository<SolicitudCotizacion, Long> {

    // Para el folio: el siguiente es este número más uno
    @Query("select coalesce(max(s.id), 0) from SolicitudCotizacion s")
    long ultimoId();
}