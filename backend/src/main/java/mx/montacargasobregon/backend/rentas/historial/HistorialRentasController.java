package mx.montacargasobregon.backend.rentas.historial;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Historial de rentas (OHU-22). La tabla usa GET /api/rentas, que ya existe;
 * aquí solo está el panel "Resumen".
 */
@RestController
@RequestMapping("/api/historial-rentas")
public class HistorialRentasController {

    private final HistorialRentasService servicio;

    public HistorialRentasController(HistorialRentasService servicio) {
        this.servicio = servicio;
    }

    /** GET /api/historial-rentas/resumen?mes=2026-12: equipos en renta y disponibles del mes (sin mes, el actual). */
    @GetMapping("/resumen")
    public ResumenMesResponse resumen(@RequestParam(required = false) String mes) {
        return servicio.resumen(mes);
    }
}
