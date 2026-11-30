package mx.montacargasobregon.backend.rentas.servicio;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.operacion.servicio.AvanceRentaService;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.rentas.repositorio.RentaRepository;


/**
 * Crea la renta de una cotización aceptada (HU-37) para que Operativo prepare la entrega.
 * Desde HU-24 la llama el contrato cuando sus pagos cubren el anticipo (ContratoService.registrarPago).
 */
@Service
public class RentaDeCotizacionService {

    private final RentaRepository repositorio;
    private final AvanceRentaService avanceRenta;

    public RentaDeCotizacionService(RentaRepository repositorio, AvanceRentaService avanceRenta) {
        this.repositorio = repositorio;
        this.avanceRenta = avanceRenta;
    }

    /**
     * Crea la renta de la cotización; si ya tiene una, regresa esa: cada cotización genera una sola.
     * La entrega nace programada, así que también nacen sus revisiones de salida, como en el flujo de Operativo.
     */
    @Transactional
    public Renta crear(Cotizacion cotizacion) {
        return repositorio.findByCotizacionId(cotizacion.getId()).orElseGet(() -> {
            Renta renta = repositorio.save(new Renta(siguienteFolio(), cotizacion));
            avanceRenta.programarRevisionesDeSalida(renta);
            return renta;
        });
    }

    /** La renta que salió de esa cotización, si ya se creó. */
    @Transactional(readOnly = true)
    public Optional<Renta> buscar(Long cotizacionId) {
        return repositorio.findByCotizacionId(cotizacionId);
    }

    /** Las rentas de esas cotizaciones, por id de cotización; las que no tienen renta no aparecen (HU-34). */
    @Transactional(readOnly = true)
    public Map<Long, Renta> buscarDeCotizaciones(Collection<Long> cotizacionIds) {
        if (cotizacionIds.isEmpty()) {
            return Map.of();
        }
        return repositorio.findByCotizacionIdIn(cotizacionIds).stream()
                .collect(Collectors.toMap(r -> r.getCotizacion().getId(), r -> r));
    }

    // Misma serie que las rentas de Operativo: R-2090 -> R-2091
    private String siguienteFolio() {
        Integer ultimo = repositorio.ultimoNumeroFolio();
        return String.format("R-%04d", ultimo == null ? 1 : ultimo + 1);
    }
}
