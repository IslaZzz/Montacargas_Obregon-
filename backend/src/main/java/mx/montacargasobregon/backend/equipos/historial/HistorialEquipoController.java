package mx.montacargasobregon.backend.equipos.historial;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Ficha e historial de un equipo (OHU-21). */
@RestController
public class HistorialEquipoController {

    private final HistorialEquipoService servicio;

    public HistorialEquipoController(HistorialEquipoService servicio) {
        this.servicio = servicio;
    }

    /** GET /api/equipos/5/ficha: datos del equipo 5 y la renta en la que está; la ven los dos roles. */
    @GetMapping("/api/equipos/{id}/ficha")
    public FichaEquipoResponse ficha(@PathVariable Long id) {
        return servicio.ficha(id);
    }

    /** GET /api/historial-equipos/5: rentas, mantenimientos y daños del equipo 5; solo gerencia. */
    @GetMapping("/api/historial-equipos/{id}")
    public HistorialEquipoResponse historial(@PathVariable Long id) {
        return servicio.historial(id);
    }
}
