package mx.montacargasobregon.backend.equipos.controlador;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import mx.montacargasobregon.backend.equipos.dto.CategoriaLibreResponse;
import mx.montacargasobregon.backend.equipos.dto.CategoriaResponse;
import mx.montacargasobregon.backend.equipos.servicio.CategoriaService;
import mx.montacargasobregon.backend.equipos.servicio.DisponibilidadPublicaService;

@RestController
@RequestMapping("/api/publico")
public class DisponibilidadPublicaController {

    private final CategoriaService categorias;
    private final DisponibilidadPublicaService disponibilidad;

    public DisponibilidadPublicaController(CategoriaService categorias, DisponibilidadPublicaService disponibilidad) {
        this.categorias = categorias;
        this.disponibilidad = disponibilidad;
    }

    @GetMapping("/categorias")
    public List<CategoriaResponse> categorias() {
        return categorias.listar().stream().map(c -> new CategoriaResponse(c.getId(), c.getNombre())).toList();
    }

    @GetMapping("/disponibilidad")
    public List<CategoriaLibreResponse> disponibilidad(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) List<Long> categoriaIds) {
        return disponibilidad.consultar(desde, hasta, categoriaIds);
    }
}
