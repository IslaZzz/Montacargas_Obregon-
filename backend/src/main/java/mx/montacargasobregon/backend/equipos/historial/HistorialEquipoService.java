package mx.montacargasobregon.backend.equipos.historial;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.cobros.modelo.Cobro;
import mx.montacargasobregon.backend.equipos.consulta.ConsultaEquiposService;
import mx.montacargasobregon.backend.equipos.consulta.EquipoEstadoResponse;
import mx.montacargasobregon.backend.equipos.dto.EspecificacionResponse;
import mx.montacargasobregon.backend.equipos.historial.HistorialEquipoResponse.Evento;
import mx.montacargasobregon.backend.equipos.historial.HistorialEquipoResponse.EventoDano;
import mx.montacargasobregon.backend.equipos.historial.HistorialEquipoResponse.EventoMantenimiento;
import mx.montacargasobregon.backend.equipos.historial.HistorialEquipoResponse.EventoRenta;
import mx.montacargasobregon.backend.equipos.historial.HistorialEquipoResponse.TipoEvento;
import mx.montacargasobregon.backend.equipos.modelo.Equipo;
import mx.montacargasobregon.backend.equipos.modelo.Etiqueta;
import mx.montacargasobregon.backend.equipos.modelo.TipoCampo;
import mx.montacargasobregon.backend.mantenimientos.modelo.Mantenimiento;
import mx.montacargasobregon.backend.mantenimientos.modelo.TareaMantenimiento;
import mx.montacargasobregon.backend.rentas.modelo.EquipoRenta;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.revisiones.modelo.EstadoInspeccion;
import mx.montacargasobregon.backend.revisiones.modelo.EstadoRevision;
import mx.montacargasobregon.backend.revisiones.modelo.ResultadoRevision;
import mx.montacargasobregon.backend.revisiones.modelo.Revision;
import mx.montacargasobregon.backend.revisiones.modelo.TipoRevision;
import mx.montacargasobregon.backend.revisiones.modelo.ValorRevision;
import mx.montacargasobregon.backend.traslados.modelo.TipoTraslado;
import mx.montacargasobregon.backend.traslados.modelo.Traslado;
import mx.montacargasobregon.backend.comun.Persona;

/** Ficha y bitácora de un equipo: quién lo rentó, cuándo tuvo mantenimiento y qué daños ha sufrido (OHU-21). */
@Service
public class HistorialEquipoService {

    static final String BAJA = "BAJA";

    private final HistorialEquipoRepository repositorio;
    private final ConsultaEquiposService consultaEquipos;

    public HistorialEquipoService(HistorialEquipoRepository repositorio, ConsultaEquiposService consultaEquipos) {
        this.repositorio = repositorio;
        this.consultaEquipos = consultaEquipos;
    }

    /** Datos del equipo, especificaciones de su modelo y la renta en la que está; 404 si no existe. */
    @Transactional(readOnly = true)
    public FichaEquipoResponse ficha(Long id) {
        Equipo equipo = buscar(id);
        EquipoEstadoResponse comoSeMuestra = estadoActual(id);

        FichaEquipoResponse.RentaActual rentaActual = null;
        if (comoSeMuestra != null && comoSeMuestra.rentaId() != null) {
            rentaActual = repositorio.rentasDelEquipo(id).stream()
                    .map(EquipoRenta::getRenta)
                    .filter(r -> r.getId().equals(comoSeMuestra.rentaId()))
                    .findFirst()
                    .map(r -> new FichaEquipoResponse.RentaActual(r.getId(), r.getFolio(),
                            nombreCliente(r.getCliente()), r.getFechaInicio(), r.getFechaFin()))
                    .orElse(null);
        }

        // Las fotos no se muestran en la ficha; los campos vacíos tampoco
        List<EspecificacionResponse> especificaciones = equipo.getModelo().getEspecificaciones().stream()
                .filter(v -> v.getCampo().getTipo() != TipoCampo.FOTO)
                .filter(v -> v.getValor() != null && !v.getValor().isBlank())
                .map(EspecificacionResponse::toResponse)
                .sorted(Comparator.comparingInt(EspecificacionResponse::orden))
                .toList();

        return new FichaEquipoResponse(equipo.getId(), equipo.getNumeroUnidad(), equipo.getNumeroSerie(),
                equipo.getAnioCompra(), equipo.getModelo().getCategoria().getNombre(),
                equipo.getModelo().getMarca(), equipo.getModelo().getNombre(), estadoDe(comoSeMuestra),
                equipo.getEtiquetas().stream().map(Etiqueta::getNombre).sorted().toList(),
                especificaciones, rentaActual);
    }

    /** Rentas, mantenimientos y daños del equipo, del más reciente al más antiguo; 404 si no existe. */
    @Transactional(readOnly = true)
    public HistorialEquipoResponse historial(Long id) {
        Equipo equipo = buscar(id);
        List<EquipoRenta> enRentas = repositorio.rentasDelEquipo(id);
        List<Revision> revisiones = repositorio.revisionesDelEquipo(id);

        List<Evento> eventos = new ArrayList<>();
        eventos.addAll(rentas(enRentas, revisiones));
        eventos.addAll(mantenimientos(repositorio.mantenimientosDelEquipo(id)));
        eventos.addAll(danos(revisiones, repositorio.cobrosDelEquipo(id)));
        // Del más reciente al más antiguo; en la misma fecha, renta, mantenimiento y daño
        eventos.sort(Comparator.comparing(Evento::fecha).reversed()
                .thenComparing(Evento::tipo));

        int numRentas = contar(eventos, TipoEvento.RENTA);
        int numMantenimientos = contar(eventos, TipoEvento.MANTENIMIENTO);
        int numDanos = contar(eventos, TipoEvento.DANO);
        // Como en Equipos: "Toyota 8FGU25"
        String nombreEquipo = equipo.getModelo().getMarca() + " " + equipo.getModelo().getNombre();
        return new HistorialEquipoResponse(equipo.getId(), equipo.getNumeroUnidad(), nombreEquipo,
                estadoDe(estadoActual(id)), numRentas, numMantenimientos, numDanos, eventos);
    }

    // ===== Rentas =====

    private List<Evento> rentas(List<EquipoRenta> enRentas, List<Revision> revisiones) {
        if (enRentas.isEmpty()) {
            return List.of();
        }
        // Revisiones terminadas por renta del equipo: [salida, devolución]
        Map<Long, Revision> salidas = new HashMap<>();
        Map<Long, Revision> devoluciones = new HashMap<>();
        for (Revision revision : revisiones) {
            if (revision.getEstado() != EstadoRevision.COMPLETADA) {
                continue;
            }
            Map<Long, Revision> destino = revision.getTipo() == TipoRevision.SALIDA ? salidas : devoluciones;
            destino.merge(revision.getEquipoRenta().getId(), revision, HistorialEquipoService::masReciente);
        }

        // Quién terminó la entrega y la recolección de cada renta (la más reciente si se reprogramó)
        List<Long> rentaIds = enRentas.stream().map(er -> er.getRenta().getId()).distinct().toList();
        Map<Long, Traslado> entregas = new HashMap<>();
        Map<Long, Traslado> recolecciones = new HashMap<>();
        for (Traslado traslado : repositorio.trasladosTerminados(rentaIds)) {
            Map<Long, Traslado> destino = traslado.getTipo() == TipoTraslado.ENTREGA ? entregas : recolecciones;
            destino.merge(traslado.getRenta().getId(), traslado,
                    (a, b) -> fechaDe(a).isAfter(fechaDe(b)) ? a : b);
        }

        List<Evento> eventos = new ArrayList<>();
        for (EquipoRenta er : enRentas) {
            Renta renta = er.getRenta();
            EventoRenta evento = new EventoRenta(renta.getId(), renta.getFolio(), nombreCliente(renta.getCliente()),
                    renta.getFechaInicio(), renta.getFechaFin(), renta.getEstado().name(),
                    resultadoDe(salidas.get(er.getId())), resultadoDe(devoluciones.get(er.getId())),
                    responsableDe(entregas.get(renta.getId())), responsableDe(recolecciones.get(renta.getId())));
            eventos.add(new Evento(TipoEvento.RENTA, renta.getFechaInicio().atStartOfDay(), evento, null, null));
        }
        return eventos;
    }

    // ===== Mantenimientos =====

    private static List<Evento> mantenimientos(List<Mantenimiento> mantenimientos) {
        return mantenimientos.stream().map(m -> {
            Renta deLaRenta = m.getRevision() == null ? null : m.getRevision().getEquipoRenta().getRenta();
            String trabajo = m.getTareas().stream()
                    .map(TareaMantenimiento::getTrabajoRealizado)
                    .filter(t -> t != null && !t.isBlank())
                    .collect(Collectors.joining(". "));
            EventoMantenimiento evento = new EventoMantenimiento(m.getId(), m.getTipo().name(), m.getEstado().name(),
                    m.getDescripcionFalla(), trabajo.isEmpty() ? null : trabajo,
                    nombre(m.getMecanico()), nombre(m.getReportadoPor()),
                    m.getRevision() == null ? null : m.getRevision().getTipo().name(),
                    deLaRenta == null ? null : deLaRenta.getId(), deLaRenta == null ? null : deLaRenta.getFolio(),
                    m.getFechaFin());
            return new Evento(TipoEvento.MANTENIMIENTO, m.getFechaReporte(), null, evento, null);
        }).toList();
    }

    // ===== Daños =====

    private static List<Evento> danos(List<Revision> revisiones, List<Cobro> cobros) {
        List<Evento> eventos = new ArrayList<>();
        // Devoluciones en las que el mecánico encontró algo
        for (Revision revision : revisiones) {
            if (revision.getTipo() != TipoRevision.ENTRADA || revision.getEstado() != EstadoRevision.COMPLETADA
                    || revision.getResultado() == null || revision.getResultado() == ResultadoRevision.SIN_NOVEDAD) {
                continue;
            }
            Renta renta = revision.getEquipoRenta().getRenta();
            EventoDano evento = new EventoDano("REVISION", revision.getResultado().name(), null,
                    detalleDe(revision), nombre(revision.getMecanico()), renta.getId(), renta.getFolio());
            eventos.add(new Evento(TipoEvento.DANO, fechaDe(revision), null, null, evento));
        }
        // Cobros por daños; el monto no se muestra en el historial
        for (Cobro cobro : cobros) {
            EventoDano evento = new EventoDano("COBRO", null, cobro.getConcepto(), null,
                    nombre(cobro.getRegistradoPor()), cobro.getRenta().getId(), cobro.getRenta().getFolio());
            eventos.add(new Evento(TipoEvento.DANO, cobro.getRegistradoEn(), null, null, evento));
        }
        return eventos;
    }

    // Un renglón por punto y otro para las notas (F-69): "Horquillas: dobladas\nLlantas: desgaste\nNotas del mecánico"
    static String detalleDe(Revision revision) {
        List<String> partes = new ArrayList<>();
        revision.getValores().stream()
                .filter(v -> v.getEstado() == EstadoInspeccion.ATENCION || v.getEstado() == EstadoInspeccion.FALLA)
                .sorted(Comparator.comparingInt(ValorRevision::getOrden))
                .forEach(v -> partes.add(v.getDetalle() == null || v.getDetalle().isBlank()
                        ? v.getNombre()
                        : v.getNombre() + ": " + v.getDetalle()));
        if (revision.getNotas() != null && !revision.getNotas().isBlank()) {
            partes.add(revision.getNotas().trim());
        }
        return partes.isEmpty() ? null : String.join("\n", partes);
    }

    // ===== Ayudas =====

    private Equipo buscar(Long id) {
        return repositorio.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe ese equipo"));
    }

    // Cómo se muestra hoy en Equipos; null si está dado de baja (Equipos no los muestra)
    private EquipoEstadoResponse estadoActual(Long id) {
        return consultaEquipos.consultar(null, null).stream()
                .filter(e -> e.id().equals(id))
                .findFirst()
                .orElse(null);
    }

    private static String estadoDe(EquipoEstadoResponse comoSeMuestra) {
        return comoSeMuestra == null ? BAJA : comoSeMuestra.estado().name();
    }

    private static int contar(List<Evento> eventos, TipoEvento tipo) {
        return (int) eventos.stream().filter(e -> e.tipo() == tipo).count();
    }

    private static Revision masReciente(Revision a, Revision b) {
        return fechaDe(a).isAfter(fechaDe(b)) ? a : b;
    }

    // Cuándo se terminó la revisión; si no quedó la hora, la programada
    private static LocalDateTime fechaDe(Revision revision) {
        return Objects.requireNonNullElse(revision.getFechaFin(), revision.getFechaProgramada());
    }

    private static LocalDateTime fechaDe(Traslado traslado) {
        return Objects.requireNonNullElse(traslado.getFechaFinReal(), traslado.getFechaHoraInicio());
    }

    private static String resultadoDe(Revision revision) {
        return revision == null || revision.getResultado() == null ? null : revision.getResultado().name();
    }

    private static String responsableDe(Traslado traslado) {
        return traslado == null ? null : nombre(traslado.getResponsable());
    }

    static String nombre(Persona persona) {
        if (persona == null) {
            return null;
        }
        return (persona.getNombres() + " " + persona.getApellidoPaterno()).trim();
    }

    // Igual que en el historial de rentas: la empresa, o el nombre de la persona
    static String nombreCliente(Cliente cliente) {
        if (cliente.getEmpresa() != null && !cliente.getEmpresa().isBlank()) {
            return cliente.getEmpresa();
        }
        return Stream.of(cliente.getNombre(), cliente.getApellidoPaterno(), cliente.getApellidoMaterno())
                .filter(p -> p != null && !p.isBlank())
                .collect(Collectors.joining(" "));
    }
}