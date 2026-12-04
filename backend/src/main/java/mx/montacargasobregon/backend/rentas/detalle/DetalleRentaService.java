package mx.montacargasobregon.backend.rentas.detalle;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.cobros.repositorio.CobroRepository;
import mx.montacargasobregon.backend.contratos.modelo.Contrato;
import mx.montacargasobregon.backend.contratos.repositorio.ContratoRepository;
import mx.montacargasobregon.backend.operacion.servicio.AvanceRentaService;
import mx.montacargasobregon.backend.personal.modelo.Personal;
import mx.montacargasobregon.backend.rentas.detalle.DetalleRentaResponse.DanoReportado;
import mx.montacargasobregon.backend.rentas.modelo.EstadoRenta;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.rentas.repositorio.RentaRepository;
import mx.montacargasobregon.backend.revisiones.modelo.EstadoInspeccion;
import mx.montacargasobregon.backend.revisiones.modelo.Revision;
import mx.montacargasobregon.backend.revisiones.modelo.ValorRevision;
import mx.montacargasobregon.backend.revisiones.repositorio.RevisionRepository;
import mx.montacargasobregon.backend.traslados.modelo.EstadoTraslado;
import mx.montacargasobregon.backend.traslados.modelo.TipoTraslado;
import mx.montacargasobregon.backend.traslados.modelo.Traslado;
import mx.montacargasobregon.backend.traslados.repositorio.TrasladoRepository;

/** Detalle de una renta y confirmación de su recolección. */
@Service
public class DetalleRentaService {

    private final RentaRepository rentaRepositorio;
    private final TrasladoRepository trasladoRepositorio;
    private final AvanceRentaService avanceRenta;
    private final ContratoRepository contratoRepositorio;
    private final CobroRepository cobroRepositorio;
    private final RevisionRepository revisionRepositorio;

    public DetalleRentaService(RentaRepository rentaRepositorio, TrasladoRepository trasladoRepositorio,
                               AvanceRentaService avanceRenta, ContratoRepository contratoRepositorio,
                               CobroRepository cobroRepositorio, RevisionRepository revisionRepositorio) {
        this.rentaRepositorio = rentaRepositorio;
        this.trasladoRepositorio = trasladoRepositorio;
        this.avanceRenta = avanceRenta;
        this.contratoRepositorio = contratoRepositorio;
        this.cobroRepositorio = cobroRepositorio;
        this.revisionRepositorio = revisionRepositorio;
    }

    @Transactional(readOnly = true)
    public DetalleRentaResponse obtener(Long id) {
        Renta renta = buscar(id);
        return respuesta(renta, recoleccionDe(renta));
    }

    /**
     * Confirma el horario de entrega que se acordó con el cliente, días antes del día previsto.
     * Puede ser desde el día de la cotización hasta un día antes del fin de la renta, y nunca en el pasado;
     * la renta se cobra igual porque esos días ya están apartados para el cliente.
     * Una vez confirmada ya no cambia: con ella se genera la carta. Si los equipos ya están listos,
     * nace el traslado de entrega por asignar.
     */
    @Transactional
    public DetalleRentaResponse confirmarEntrega(Long id, HorarioRecoleccionRequest datos) {
        Renta renta = buscar(id);

        if (renta.getEstado() != EstadoRenta.PROGRAMADA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La entrega se confirma mientras la renta está programada");
        }
        if (renta.isEntregaConfirmada()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La entrega de la renta " + renta.getFolio() + " ya está confirmada");
        }
        if (!datos.desde().isBefore(datos.hasta())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La hora de fin debe ser después de la de inicio");
        }
        if (datos.desde().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Elige una fecha y hora que no hayan pasado");
        }
        LocalDate dia = datos.desde().toLocalDate();
        if (dia.isBefore(renta.getFechaInicio())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La entrega no puede ser antes del " + diaMes(renta.getFechaInicio())
                            + ", el día acordado en la cotización");
        }
        LocalDate ultimoDia = ultimoDiaDeEntrega(renta);
        if (dia.isAfter(ultimoDia)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La entrega debe ser a más tardar el " + diaMes(ultimoDia)
                            + ", un día antes de que termine la renta");
        }

        renta.confirmarEntrega(datos.desde(), datos.hasta());
        avanceRenta.programarEntregaSiEstaLista(renta);
        return respuesta(renta, recoleccionDe(renta));
    }

    /** Un día antes del fin, para que el cliente use el equipo al menos un día; en una renta de un día, ese día. */
    static LocalDate ultimoDiaDeEntrega(Renta renta) {
        LocalDate anterior = renta.getFechaFin().minusDays(1);
        return anterior.isBefore(renta.getFechaInicio()) ? renta.getFechaInicio() : anterior;
    }

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es-MX"));

    private static String diaMes(LocalDate fecha) {
        return fecha.format(DIA_MES);
    }

    /**
     * Confirma o cambia el horario de recolección de una renta en curso.
     * La primera vez nace el traslado de recolección por asignar; después se le
     * cambia el horario,
     * mientras no haya iniciado y sin empalmarse con otro traslado de su operador.
     */
    @Transactional
    public DetalleRentaResponse confirmarRecoleccion(Long id, HorarioRecoleccionRequest datos) {
        Renta renta = buscar(id);

        if (renta.getEstado() != EstadoRenta.EN_CURSO) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La recolección se coordina cuando la renta está en curso");
        }
        if (!datos.desde().isBefore(datos.hasta())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La hora de fin debe ser después de la de inicio");
        }
        if (datos.desde().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Elige una fecha y hora que no hayan pasado");
        }

        Traslado traslado = recoleccionDe(renta);
        if (traslado == null) {
            avanceRenta.programarRecoleccion(renta, datos.desde(), datos.hasta());
            return respuesta(renta, recoleccionDe(renta));
        }

        if (traslado.isYaInicio()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La recolección ya inició y no se puede cambiar");
        }
        validarSinEmpalme(traslado, datos.desde(), datos.hasta());

        renta.confirmarRecoleccion(datos.desde(), datos.hasta());
        traslado.reprogramar(datos.desde(), datos.hasta());
        return respuesta(renta, traslado);
    }

    private DetalleRentaResponse respuesta(Renta renta, Traslado recoleccion) {
        return DetalleRentaResponse.de(
                renta,
                anticipoDe(renta),
                recoleccion,
                cobroRepositorio.existsByRentaId(renta.getId()),
                danosReportadosDe(renta));
    }

    // Extrae daños de revisiones de entrada completadas (valores en FALLA/ATENCION
    // o notas si no hay valores)
    private List<DanoReportado> danosReportadosDe(Renta renta) {
        List<Revision> revisiones = revisionRepositorio.buscarDanosEntradaPorRenta(renta);
        if (revisiones == null || revisiones.isEmpty()) {
            return List.of();
        }
        List<DanoReportado> danos = new ArrayList<>();
        for (Revision rv : revisiones) {
            var equipo = rv.getEquipoRenta().getEquipo();
            String nombreEquipo = equipo.getModelo().getMarca() + " " + equipo.getModelo().getNombre();
            List<ValorRevision> hallazgos = rv.getValores().stream()
                    .filter(v -> v.getEstado() == EstadoInspeccion.FALLA || v.getEstado() == EstadoInspeccion.ATENCION)
                    .toList();
            if (!hallazgos.isEmpty()) {
                for (ValorRevision v : hallazgos) {
                    danos.add(new DanoReportado(
                            equipo.getId(),
                            equipo.getNumeroUnidad(),
                            nombreEquipo,
                            v.describir(),
                            "REVISION_ENTRADA"));
                }
            } else if (rv.getNotas() != null && !rv.getNotas().isBlank()) {
                danos.add(new DanoReportado(
                        equipo.getId(),
                        equipo.getNumeroUnidad(),
                        nombreEquipo,
                        rv.getNotas().strip(),
                        "REVISION_ENTRADA"));
            }
        }
        return danos;
    }

    private Renta buscar(Long id) {
        return rentaRepositorio.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Renta no encontrada"));
    }

    // El anticipo del contrato del que nació la renta (HU-24); null si nació antes
    // de que hubiera contratos
    private BigDecimal anticipoDe(Renta renta) {
        return contratoRepositorio.findByCotizacionId(renta.getCotizacion().getId())
                .map(Contrato::getAnticipo)
                .orElse(null);
    }

    // El traslado de recolección vigente; null si todavía no hay
    private Traslado recoleccionDe(Renta renta) {
        return trasladoRepositorio
                .findFirstByRentaAndTipoAndEstadoNotOrderByIdDesc(renta, TipoTraslado.RECOLECCION,
                        EstadoTraslado.CANCELADO)
                .orElse(null);
    }

    // Si ya tiene operador, el nuevo horario no debe chocar con otro de sus
    // traslados
    private void validarSinEmpalme(Traslado traslado, LocalDateTime desde, LocalDateTime hasta) {
        Personal operador = traslado.getResponsable();
        if (operador == null) {
            return;
        }
        List<Traslado> empalmes = trasladoRepositorio.buscarEmpalmes(
                operador.getId(), desde, hasta, traslado.getId(), EstadoTraslado.CANCELADO);
        if (!empalmes.isEmpty()) {
            Traslado conflicto = empalmes.get(0);
            throw new ResponseStatusException(HttpStatus.CONFLICT, String.format(
                    "Conflicto de horario: %s ya tiene asignado el traslado %s de %02d:%02d a %02d:%02d.",
                    operador.getNombres() + " " + operador.getApellidoPaterno(),
                    conflicto.getFolio(),
                    conflicto.getFechaHoraInicio().getHour(), conflicto.getFechaHoraInicio().getMinute(),
                    conflicto.getFechaHoraFin().getHour(), conflicto.getFechaHoraFin().getMinute()));
        }
    }
}