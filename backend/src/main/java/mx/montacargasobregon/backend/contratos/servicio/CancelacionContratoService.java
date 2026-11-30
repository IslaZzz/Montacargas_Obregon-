package mx.montacargasobregon.backend.contratos.servicio;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.avisos.servicio.AvisoOperacionService;
import mx.montacargasobregon.backend.contratos.modelo.Contrato;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.operacion.servicio.AvanceRentaService;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.traslados.modelo.Traslado;
import mx.montacargasobregon.backend.traslados.repositorio.TrasladoRepository;

/** Cancelar un contrato y, si ya tiene, su renta (HU-26). */
@Service
public class CancelacionContratoService {

    private final ContratoService contratos;
    private final TrasladoRepository traslados;
    private final AvanceRentaService avanceRenta;
    private final AvisoOperacionService avisos;

    public CancelacionContratoService(ContratoService contratos, TrasladoRepository traslados,
            AvanceRentaService avanceRenta, AvisoOperacionService avisos) {
        this.contratos = contratos;
        this.traslados = traslados;
        this.avanceRenta = avanceRenta;
        this.avisos = avisos;
    }

    /**
     * El contrato pasa a Cancelado con su motivo y su fecha; no se borra. Con renta, también ella queda
     * cancelada y Operativo recibe el aviso. Los equipos quedan libres para esas fechas.
     * Responde 400 sin motivo y 409 si el contrato ya no se puede cancelar.
     */
    @Transactional
    public Contrato cancelar(Long contratoId, String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escribe el motivo de la cancelación");
        }
        Contrato contrato = contratos.obtener(contratoId);
        Renta renta = contratos.renta(contrato).orElse(null);
        if (!contrato.puedeCancelarse(renta)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este contrato ya no se puede cancelar");
        }
        // Programada pero con el operador ya en camino: los equipos van con el cliente
        if (renta != null && traslados.findByRenta(renta).stream().anyMatch(Traslado::isYaInicio)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La entrega ya va en camino: este contrato ya no se puede cancelar");
        }

        contrato.cancelar(motivo.trim(), LocalDateTime.now(Cotizacion.ZONA_HORARIA));
        if (renta != null) {
            List<Traslado> cancelados = avanceRenta.cancelarRenta(renta);
            avisos.rentaCancelada(renta, cancelados);
        }
        return contrato; // Dentro de la transacción, JPA guarda los cambios solo
    }
}
