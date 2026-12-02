package mx.montacargasobregon.backend.equipos.controlador;
import java.time.LocalDate;
import java.util.Set;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import mx.montacargasobregon.backend.equipos.dto.DisponibilidadResponse;
import mx.montacargasobregon.backend.equipos.servicio.DisponibilidadService;

@RestController
@RequestMapping("/api")
public class DisponibilidadController {

    private final DisponibilidadService servicio;

    public DisponibilidadController(DisponibilidadService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/disponibilidad")
    public DisponibilidadResponse consultar(
            @RequestParam Long categoriaId,
            @RequestParam(required = false) Long etiquetaId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return servicio.consultar(categoriaId, etiquetaId, desde, hasta);
    }

    @GetMapping("/disponibilidad/en-renta")
    public Set<Long> enRenta(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return servicio.enRenta(desde, hasta);
    }
}