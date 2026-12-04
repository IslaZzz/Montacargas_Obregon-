package mx.montacargasobregon.backend.equipos.servicio;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.equipos.dto.DisponibilidadResponse;
import mx.montacargasobregon.backend.equipos.dto.EquipoDisponibleResponse;
import mx.montacargasobregon.backend.equipos.dto.EtiquetaResponse;
import mx.montacargasobregon.backend.equipos.modelo.Equipo;
import mx.montacargasobregon.backend.equipos.modelo.EstadoEquipo;
import mx.montacargasobregon.backend.equipos.repositorio.DisponibilidadRepository;
import mx.montacargasobregon.backend.rentas.modelo.EstadoRenta;
import mx.montacargasobregon.backend.rentas.modelo.FaseEquipoRenta;

/**
 * Qué equipos se pueden rentar en unas fechas. Los ocupan las rentas activas. Una cotización aceptada no
 * aparta sus equipos: los aparta su contrato al pagar el anticipo, que es cuando nace su renta (SCRUM-113).
 */
@Service
public class DisponibilidadService {

    // Un equipo que ya regresó, o que se canceló, ya no pertenece a su renta
    private static final List<FaseEquipoRenta> FASES_TERMINADAS =
            List.of(FaseEquipoRenta.COMPLETADO, FaseEquipoRenta.CANCELADO);
    private static final List<EstadoRenta> RENTAS_ACTIVAS = List.of(EstadoRenta.PROGRAMADA, EstadoRenta.EN_CURSO);

    private final DisponibilidadRepository repositorio;

    public DisponibilidadService(DisponibilidadRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Transactional(readOnly = true)
    public DisponibilidadResponse consultar(Long categoriaId, Long etiquetaId, LocalDate desde, LocalDate hasta) {
        revisarRango(desde, hasta);

        // Equipos de la categoría que se pueden rentar, con la etiqueta si se pidió
        List<Equipo> candidatos = repositorio
                .findByModeloCategoriaIdAndEstadoOrderByNumeroUnidad(categoriaId, EstadoEquipo.OPERATIVO)
                .stream()
                .filter(e -> etiquetaId == null
                        || e.getEtiquetas().stream().anyMatch(t -> t.getId().equals(etiquetaId)))
                .toList();

        Set<Long> ocupados = ocupados(desde, hasta);

        List<EquipoDisponibleResponse> disponibles = candidatos.stream()
                .filter(e -> !ocupados.contains(e.getId()))
                .map(e -> new EquipoDisponibleResponse(
                        e.getId(),
                        e.getNumeroUnidad(),
                        e.getModelo().getNombre(),
                        EtiquetaResponse.deTodas(e.getEtiquetas()),
                        e.getModelo().getTarifaDia()))
                .toList();

        return new DisponibilidadResponse(disponibles, candidatos.size() - disponibles.size());
    }

    @Transactional(readOnly = true)
    public Map<Long, Long> libresPorCategoria(LocalDate desde, LocalDate hasta) {
        Set<Long> ocupados = ocupados(desde, hasta);
        return repositorio.findByEstado(EstadoEquipo.OPERATIVO).stream()
                .filter(e -> !ocupados.contains(e.getId()))
                .collect(Collectors.groupingBy(e -> e.getModelo().getCategoria().getId(), Collectors.counting()));
    }

    // Equipos ocupados por rentas, también las que nacieron al pagar el anticipo de un contrato.
    // Se deja 1 día de margen antes y después
    private Set<Long> ocupados(LocalDate desde, LocalDate hasta) {
        return new HashSet<>(repositorio.idsOcupadosPorRentas(FaseEquipoRenta.EN_REVISION_ENTRADA,
                FASES_TERMINADAS, RENTAS_ACTIVAS, desde.minusDays(1), hasta.plusDays(1)));
    }

    /**
     * De esos equipos, los que ya están en una renta activa entre desde y hasta, contando ambos días: la de un
     * contrato que ya pagó su anticipo (SCRUM-113) o una de Operativo. Sin el día de margen de la búsqueda.
     */
    @Transactional(readOnly = true)
    public Set<Long> enRenta(Collection<Long> equipoIds, LocalDate desde, LocalDate hasta) {
        if (equipoIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(repositorio.idsEnRentas(equipoIds, FASES_TERMINADAS, RENTAS_ACTIVAS, desde, hasta));
    }

    @Transactional(readOnly = true)
    public Set<Long> enRenta(LocalDate desde, LocalDate hasta) {
        revisarRango(desde, hasta);
        return new HashSet<>(repositorio.idsEnRentasEntre(FASES_TERMINADAS, RENTAS_ACTIVAS, desde, hasta));
    }

    private static void revisarRango(LocalDate desde, LocalDate hasta) {
        if (hasta.isBefore(desde)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La fecha final no puede ser anterior a la inicial.");
        }
    }

    /**
     * Toma esos equipos en la base hasta que termine la transacción de quien llama. Si otra transacción ya
     * tomó alguno, espera a que termine: así dos contratos con un mismo equipo que pagan su anticipo al mismo
     * tiempo se revisan uno después del otro (SCRUM-113).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void tomar(Collection<Long> equipoIds) {
        if (!equipoIds.isEmpty()) {
            repositorio.tomar(equipoIds);
        }
    }
}
