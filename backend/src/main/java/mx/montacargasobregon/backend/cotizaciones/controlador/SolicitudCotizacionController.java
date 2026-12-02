package mx.montacargasobregon.backend.cotizaciones.controlador;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import mx.montacargasobregon.backend.clientes.dto.ClienteCandidatoResponse;
import mx.montacargasobregon.backend.cotizaciones.dto.CrearSolicitudRequest;
import mx.montacargasobregon.backend.cotizaciones.dto.DescartarSolicitudRequest;
import mx.montacargasobregon.backend.cotizaciones.dto.SolicitudResponse;
import mx.montacargasobregon.backend.cotizaciones.dto.SolicitudResumenResponse;
import mx.montacargasobregon.backend.cotizaciones.modelo.EstadoSolicitud;
import mx.montacargasobregon.backend.cotizaciones.modelo.SolicitudCotizacion;
import mx.montacargasobregon.backend.cotizaciones.servicio.SolicitudCotizacionService;

/** El cliente envía su solicitud sin iniciar sesión (POST); el resto es para la oficina. */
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

    @GetMapping
    public List<SolicitudResumenResponse> listar(@RequestParam(required = false) EstadoSolicitud estado) {
        return servicio.listar(estado).stream().map(SolicitudResumenResponse::de).toList();
    }

    @GetMapping("/nuevas/total")
    public long totalNuevas() {
        return servicio.totalNuevas();
    }

    @GetMapping("/{id}")
    public SolicitudResponse obtener(@PathVariable Long id) {
        return SolicitudResponse.de(servicio.obtener(id));
    }

    @GetMapping("/{id}/clientes-candidatos")
    public List<ClienteCandidatoResponse> candidatos(@PathVariable Long id) {
        SolicitudCotizacion solicitud = servicio.obtenerNueva(id);
        return servicio.candidatos(solicitud).stream()
                .map(c -> ClienteCandidatoResponse.de(c, solicitud))
                .toList();
    }

    @PatchMapping("/{id}/descartar")
    public SolicitudResponse descartar(@PathVariable Long id, @Valid @RequestBody DescartarSolicitudRequest datos) {
        return SolicitudResponse.de(servicio.descartar(id, datos.motivo()));
    }
}