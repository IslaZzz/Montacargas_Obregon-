package mx.montacargasobregon.backend.avisos.servicio;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.avisos.dto.AvisoOperacionResponse;
import mx.montacargasobregon.backend.avisos.modelo.AvisoOperacion;
import mx.montacargasobregon.backend.avisos.modelo.TipoAvisoOperacion;
import mx.montacargasobregon.backend.avisos.repositorio.AvisoOperacionRepository;
import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.mantenimientos.modelo.Mantenimiento;
import mx.montacargasobregon.backend.mantenimientos.modelo.TareaMantenimiento;
import mx.montacargasobregon.backend.personal.modelo.Personal;
import mx.montacargasobregon.backend.rentas.modelo.FaseEquipoRenta;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.revisiones.modelo.Revision;
import mx.montacargasobregon.backend.traslados.modelo.Traslado;
import mx.montacargasobregon.backend.usuarios.TipoUsuario;
import mx.montacargasobregon.backend.usuarios.Usuario;
import mx.montacargasobregon.backend.usuarios.repositorio.UsuarioRepository;

/**
 * Avisos de la operación. La oficina (cada auxiliar activo) se entera de cómo van los traslados,
 * de cómo terminan las revisiones, de las tareas de mantenimiento que el mecánico no pudo completar
 * y de las rentas canceladas.
 * El operador se entera cuando le quitan o le cancelan una tarea. Cada destinatario marca los suyos como leídos.
 */
@Service
public class AvisoOperacionService {

    private final AvisoOperacionRepository avisos;
    private final UsuarioRepository usuarios;

    public AvisoOperacionService(AvisoOperacionRepository avisos, UsuarioRepository usuarios) {
        this.avisos = avisos;
        this.usuarios = usuarios;
    }

    // ---- lo que pasa en campo (se llama desde los servicios de traslados) ----

    /** OHU10: el operador salió con los equipos de la entrega. */
    @Transactional
    public void trasladoIniciado(Traslado traslado) {
        avisarOficina(TipoAvisoOperacion.TRASLADO_INICIADO, traslado,
                "Traslado iniciado: " + traslado.getFolio(),
                operador(traslado) + " salió con " + equipos(traslado.getRenta()) + ". " + renta(traslado));
    }

    /** OHU11: los equipos quedaron entregados e instalados con el cliente. */
    @Transactional
    public void entregaRegistrada(Traslado traslado) {
        avisarOficina(TipoAvisoOperacion.ENTREGA_REGISTRADA, traslado,
                "Entrega registrada: " + traslado.getFolio(),
                operador(traslado) + " entregó e instaló " + equipos(traslado.getRenta()) + ". " + renta(traslado));
    }

    /** OHU14: el operador recogió los equipos y van de regreso. */
    @Transactional
    public void recoleccionConfirmada(Traslado traslado) {
        avisarOficina(TipoAvisoOperacion.RECOLECCION_CONFIRMADA, traslado,
                "Equipos de regreso: " + traslado.getFolio(),
                operador(traslado) + " recogió " + equipos(traslado.getRenta()) + ". " + renta(traslado));
    }

    /** OHU15: los equipos llegaron a la oficina; falta asignar su revisión de entrada. */
    @Transactional
    public void equiposRecibidos(Traslado traslado) {
        avisarOficina(TipoAvisoOperacion.EQUIPOS_RECIBIDOS, traslado,
                "Equipos recibidos en oficina: " + traslado.getFolio(),
                "Asigna la revisión de entrada de " + equipos(traslado.getRenta()) + ". " + renta(traslado));
    }

    /** OHU09: la tarea pasó a otro operador; el anterior se entera en su app. */
    @Transactional
    public void tareaReasignada(Traslado traslado, Personal anterior) {
        avisos.save(AvisoOperacion.paraPersonal(anterior, TipoAvisoOperacion.TAREA_REASIGNADA,
                tituloReasignada(traslado),
                "Ya no está en tu lista. Renta " + traslado.getRenta().getFolio() + ", "
                        + cliente(traslado.getRenta().getCliente()) + ".",
                traslado.getRenta(), LocalDateTime.now()));
    }

    /**
     * OHU09: la tarea volvió a un operador que la tenía. El aviso de que se le había quitado
     * ya no es cierto, así que se borra.
     */
    @Transactional
    public void tareaRecuperada(Traslado traslado, Personal operador) {
        avisos.borrarDePersonal(operador.getId(), TipoAvisoOperacion.TAREA_REASIGNADA, tituloReasignada(traslado));
    }

    // ---- lo que pasa en las revisiones (se llama desde las revisiones del mecánico) ----

    /** OHU07: la revisión de salida terminó sin falla y el equipo está listo para entrega. */
    @Transactional
    public void equipoListo(Revision revision) {
        Renta renta = revision.getEquipoRenta().getRenta();
        avisarOficina(TipoAvisoOperacion.EQUIPO_LISTO, renta, "Listo para entrega: " + unidad(revision),
                nombre(revision.getMecanico(), "El mecánico") + " terminó la revisión de salida. " + renta(renta));
    }

    /** OHU07: la revisión de salida encontró una falla; hay que asignar el mantenimiento a un mecánico. */
    @Transactional
    public void fallaReportada(Revision revision, String falla) {
        Renta renta = revision.getEquipoRenta().getRenta();
        avisarOficina(TipoAvisoOperacion.FALLA_REPORTADA, renta, "Falla en la revisión de salida: " + unidad(revision),
                recortar(nombre(revision.getMecanico(), "El mecánico") + " reportó " + falla
                        + ". Asigna el mantenimiento. " + renta(renta)));
    }

    /**
     * OHU16: el equipo regresó peor que como salió. Lleva los puntos que empeoraron y, si hubo falla,
     * que ya hay un mantenimiento por asignar.
     */
    @Transactional
    public void regresoConDanos(Revision revision, List<String> cambios, boolean conMantenimiento) {
        Renta renta = revision.getEquipoRenta().getRenta();
        String queCambio = cambios.isEmpty() ? "Se encontró una falla" : String.join("; ", cambios);
        avisarOficina(TipoAvisoOperacion.REGRESO_CON_DANOS, renta, "Regresó con daños: " + unidad(revision),
                recortar(queCambio + ". " + (conMantenimiento ? "Se creó un mantenimiento por asignar. " : "")
                        + renta(renta)));
    }

    // ---- lo que pasa en el taller (se llama desde los mantenimientos del mecánico) ----

    /** OHU19: el mecánico no pudo completar una tarea; la oficina tiene que resolverlo. */
    @Transactional
    public void tareaNoCompletada(Mantenimiento mantenimiento, TareaMantenimiento tarea, String mensaje) {
        Renta renta = mantenimiento.getRevision() == null ? null : mantenimiento.getRevision().getEquipoRenta().getRenta();
        String detalle = nombre(mantenimiento.getMecanico(), "El mecánico") + " no pudo completar \""
                + tarea.getTitulo() + "\": " + mensaje;
        avisarOficina(TipoAvisoOperacion.TAREA_NO_COMPLETADA, renta,
                "No se pudo completar una tarea: " + mantenimiento.getEquipo().getNumeroUnidad(),
                recortar(detalle));
    }

    // ---- cancelación (la llama comercial) ----

    /**
     * HU-26: el cliente canceló antes de la entrega. La oficina ya no la prepara y el operador que tenía
     * asignado un traslado se entera de que salió de su lista.
     */
    @Transactional
    public void rentaCancelada(Renta renta, List<Traslado> cancelados) {
        int total = renta.getEquipos().size();
        avisarOficina(TipoAvisoOperacion.RENTA_CANCELADA, renta, "Renta cancelada: " + renta.getFolio(),
                "El cliente canceló: ya no se " + (total == 1 ? "entrega 1 equipo" : "entregan " + total + " equipos")
                        + ". Renta " + renta.getFolio() + ", " + cliente(renta.getCliente()) + ".");

        cancelados.stream()
                .filter(t -> t.getResponsable() != null)
                .forEach(t -> avisos.save(AvisoOperacion.paraPersonal(t.getResponsable(),
                        TipoAvisoOperacion.RENTA_CANCELADA, "La tarea " + t.getFolio() + " se canceló",
                        "Ya no está en tu lista. Renta " + renta.getFolio() + ", " + cliente(renta.getCliente()) + ".",
                        renta, LocalDateTime.now())));
    }

    // ---- oficina ----

    @Transactional(readOnly = true)
    public List<AvisoOperacionResponse> listar(String correo) {
        return avisos.findTop20ByUsuarioIdOrderByFechaDesc(usuario(correo).getId()).stream()
                .map(AvisoOperacionResponse::de)
                .toList();
    }

    /** Marca todos los avisos del usuario como leídos y devuelve la lista ya actualizada. */
    @Transactional
    public List<AvisoOperacionResponse> marcarLeidos(String correo) {
        avisos.marcarLeidosDeUsuario(usuario(correo).getId());
        return listar(correo);
    }

    /** Marca un aviso como leído y devuelve la lista ya actualizada. Un aviso ajeno no se modifica. */
    @Transactional
    public List<AvisoOperacionResponse> marcarLeido(Long id, String correo) {
        avisos.marcarLeidoDeUsuario(id, usuario(correo).getId());
        return listar(correo);
    }

    // ---- app móvil ----

    @Transactional(readOnly = true)
    public List<AvisoOperacionResponse> pendientesDe(Long personalId) {
        return avisos.findByPersonalIdAndLeidoFalseOrderByFechaDesc(personalId).stream()
                .map(AvisoOperacionResponse::de)
                .toList();
    }

    @Transactional
    public void marcarLeidosDe(Long personalId) {
        avisos.marcarLeidosDePersonal(personalId);
    }

    // ---- apoyo ----

    /** Un aviso para cada auxiliar activo: cada quien lo marca como leído por su lado. */
    private void avisarOficina(TipoAvisoOperacion tipo, Traslado traslado, String titulo, String detalle) {
        avisarOficina(tipo, traslado.getRenta(), titulo, detalle);
    }

    /** Igual, para lo que no viene de un traslado. La renta puede ser null (un mantenimiento sin renta). */
    private void avisarOficina(TipoAvisoOperacion tipo, Renta renta, String titulo, String detalle) {
        LocalDateTime ahora = LocalDateTime.now();
        List<AvisoOperacion> nuevos = usuarios.findAll().stream()
                .filter(u -> u.getTipo() == TipoUsuario.AUXILIAR && u.isActivo())
                .map(u -> AvisoOperacion.paraUsuario(u, tipo, titulo, detalle, renta, ahora))
                .toList();
        avisos.saveAll(nuevos);
    }

    private Usuario usuario(String correo) {
        return usuarios.findByCorreoIgnoreCase(correo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Inicia sesión para continuar"));
    }

    private static String operador(Traslado traslado) {
        Personal p = traslado.getResponsable();
        return p == null ? "El operador" : (p.getNombres() + " " + p.getApellidoPaterno()).trim();
    }

    private static String nombre(Personal p, String siNoHay) {
        return p == null ? siNoHay : (p.getNombres() + " " + p.getApellidoPaterno()).trim();
    }

    private static String unidad(Revision revision) {
        return revision.getEquipoRenta().getEquipo().getNumeroUnidad();
    }

    private static String tituloReasignada(Traslado traslado) {
        return "La tarea " + traslado.getFolio() + " se reasignó";
    }

    // El detalle del aviso admite 300 caracteres
    private static String recortar(String detalle) {
        return detalle.length() <= 300 ? detalle : detalle.substring(0, 297) + "...";
    }

    private static String equipos(Renta renta) {
        long total = renta.getEquipos().stream().filter(er -> er.getFase() != FaseEquipoRenta.CANCELADO).count();
        return total + (total == 1 ? " equipo" : " equipos");
    }

    private static String renta(Traslado traslado) {
        return renta(traslado.getRenta());
    }

    private static String renta(Renta renta) {
        return "Renta " + renta.getFolio() + ", " + cliente(renta.getCliente()) + ".";
    }

    private static String cliente(Cliente c) {
        return c.getEmpresa() != null && !c.getEmpresa().isBlank()
                ? c.getEmpresa()
                : (c.getNombre() + " " + c.getApellidoPaterno()).trim();
    }
}