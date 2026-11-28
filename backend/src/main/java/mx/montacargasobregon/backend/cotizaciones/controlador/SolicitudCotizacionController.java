package mx.montacargasobregon.backend.cotizaciones.controlador;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import mx.montacargasobregon.backend.cotizaciones.dto.CrearSolicitudRequest;
import mx.montacargasobregon.backend.cotizaciones.dto.SolicitudResponse;
import mx.montacargasobregon.backend.cotizaciones.servicio.SolicitudCotizacionService;

/** Ruta pública: el cliente envía su solicitud sin iniciar sesión. */
@RestController
@RequestMapping("/api/solicitudes")
public class SolicitudCotizacionController {

    private final SolicitudCotizacionService servicio;

    public SolicitudCotizacionController(SolicitudCotizacionService servicio) {
        this.servicio = servicio;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SolicitudResponse crear(@Valid @RequestBody CrearSolicitudRequest datos) {
        return SolicitudResponse.de(servicio.crear(datos));
    }
}