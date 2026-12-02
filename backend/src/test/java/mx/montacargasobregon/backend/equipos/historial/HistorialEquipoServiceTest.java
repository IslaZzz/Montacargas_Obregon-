package mx.montacargasobregon.backend.equipos.historial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.cobros.modelo.Cobro;
import mx.montacargasobregon.backend.equipos.consulta.ConsultaEquiposService;
import mx.montacargasobregon.backend.equipos.consulta.EquipoEstadoResponse;
import mx.montacargasobregon.backend.equipos.consulta.EstadoConsultaEquipo;
import mx.montacargasobregon.backend.equipos.historial.HistorialEquipoResponse.Evento;
import mx.montacargasobregon.backend.equipos.historial.HistorialEquipoResponse.TipoEvento;
import mx.montacargasobregon.backend.equipos.modelo.Categoria;
import mx.montacargasobregon.backend.equipos.modelo.Equipo;
import mx.montacargasobregon.backend.equipos.modelo.Modelo;
import mx.montacargasobregon.backend.mantenimientos.modelo.EstadoMantenimiento;
import mx.montacargasobregon.backend.mantenimientos.modelo.Mantenimiento;
import mx.montacargasobregon.backend.mantenimientos.modelo.TareaMantenimiento;
import mx.montacargasobregon.backend.mantenimientos.modelo.TipoMantenimiento;
import mx.montacargasobregon.backend.personal.modelo.Personal;
import mx.montacargasobregon.backend.rentas.modelo.EquipoRenta;
import mx.montacargasobregon.backend.rentas.modelo.EstadoRenta;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.revisiones.modelo.EstadoInspeccion;
import mx.montacargasobregon.backend.revisiones.modelo.EstadoRevision;
import mx.montacargasobregon.backend.revisiones.modelo.ResultadoRevision;
import mx.montacargasobregon.backend.revisiones.modelo.Revision;
import mx.montacargasobregon.backend.revisiones.modelo.TipoRevision;
import mx.montacargasobregon.backend.revisiones.modelo.ValorRevision;
import mx.montacargasobregon.backend.traslados.modelo.TipoTraslado;
import mx.montacargasobregon.backend.traslados.modelo.Traslado;
import mx.montacargasobregon.backend.usuarios.Usuario;

// Las entidades de renta, revisión, traslado, mantenimiento y cobro son simuladas: solo importan sus datos
class HistorialEquipoServiceTest {

    private static final Long ID = 7L;

    private HistorialEquipoRepository repositorio;
    private ConsultaEquiposService consultaEquipos;
    private HistorialEquipoService servicio;
    private Equipo equipo;

    @BeforeEach
    void preparar() {
        repositorio = mock(HistorialEquipoRepository.class);
        consultaEquipos = mock(ConsultaEquiposService.class);
        servicio = new HistorialEquipoService(repositorio, consultaEquipos);

        Categoria categoria = new Categoria("Montacargas");
        Modelo modelo = new Modelo("P3000", "Caterpillar", "CAT-P3000", null, new BigDecimal("900.00"), categoria);
        equipo = new Equipo("MTC-03", "AT0000003", 2021, modelo);
        ReflectionTestUtils.setField(equipo, "id", ID);
        when(repositorio.findById(ID)).thenReturn(Optional.of(equipo));
        when(repositorio.rentasDelEquipo(ID)).thenReturn(List.of());
        when(repositorio.revisionesDelEquipo(ID)).thenReturn(List.of());
        when(repositorio.mantenimientosDelEquipo(ID)).thenReturn(List.of());
        when(repositorio.cobrosDelEquipo(ID)).thenReturn(List.of());
        when(repositorio.trasladosTerminados(any())).thenReturn(List.of());
        when(consultaEquipos.consultar(null, null)).thenReturn(List.of(
                new EquipoEstadoResponse(ID, "MTC-03", "Caterpillar P3000", "Montacargas",
                        EstadoConsultaEquipo.EN_RENTA, 20L, "R-1035")));
    }

    // ===== Historial =====

    @Test
    void juntaRentasMantenimientosYDanosDelMasRecienteAlMasAntiguo() {
        Renta renta = renta(20L, "R-1035", "Agroindustrias del Valle", EstadoRenta.CERRADA,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 10));
        EquipoRenta enRenta = equipoRenta(100L, renta);
        Revision salida = revision(enRenta, TipoRevision.SALIDA, ResultadoRevision.SIN_NOVEDAD,
                LocalDateTime.of(2026, 9, 30, 12, 0), null, List.of());
        Revision devolucion = revision(enRenta, TipoRevision.ENTRADA, ResultadoRevision.CON_OBSERVACIONES,
                LocalDateTime.of(2026, 10, 11, 9, 30), "Se revisó con carga",
                List.of(valor("Horquillas", 2, EstadoInspeccion.FALLA, "Izquierda doblada"),
                        valor("Llantas", 1, EstadoInspeccion.ATENCION, null),
                        valor("Luces", 3, EstadoInspeccion.BIEN, null)));
        Mantenimiento preventivo = mantenimiento(TipoMantenimiento.PREVENTIVO, "Cambio de aceite",
                LocalDateTime.of(2026, 9, 2, 16, 15), "Cambió aceite y filtros");
        Cobro cobro = cobro(renta, "Horquilla izquierda doblada", LocalDateTime.of(2026, 10, 12, 10, 0));
        when(repositorio.rentasDelEquipo(ID)).thenReturn(List.of(enRenta));
        when(repositorio.revisionesDelEquipo(ID)).thenReturn(List.of(salida, devolucion));
        List<Traslado> traslados = List.of(
                traslado(renta, TipoTraslado.ENTREGA, "Luis", "Valenzuela"),
                traslado(renta, TipoTraslado.RECOLECCION, "Ramón", "Félix"));
        when(repositorio.trasladosTerminados(List.of(20L))).thenReturn(traslados);
        when(repositorio.mantenimientosDelEquipo(ID)).thenReturn(List.of(preventivo));
        when(repositorio.cobrosDelEquipo(ID)).thenReturn(List.of(cobro));

        HistorialEquipoResponse h = servicio.historial(ID);

        assertEquals("MTC-03", h.numeroUnidad());
        assertEquals("Caterpillar P3000", h.equipo());
        assertEquals("EN_RENTA", h.estado());
        assertEquals(1, h.rentas());
        assertEquals(1, h.mantenimientos());
        assertEquals(2, h.danos());
        assertEquals(List.of(TipoEvento.DANO, TipoEvento.DANO, TipoEvento.RENTA, TipoEvento.MANTENIMIENTO),
                h.eventos().stream().map(Evento::tipo).toList());

        // El cobro: concepto y quién lo registró, sin monto
        var delCobro = h.eventos().get(0).dano();
        assertEquals("COBRO", delCobro.origen());
        assertEquals("Horquilla izquierda doblada", delCobro.titulo());
        assertEquals("Laura Gómez", delCobro.quien());
        assertEquals("R-1035", delCobro.rentaFolio());

        // La devolución con observaciones, con lo que encontró el mecánico en orden
        var deLaRevision = h.eventos().get(1).dano();
        assertEquals("REVISION", deLaRevision.origen());
        assertEquals("CON_OBSERVACIONES", deLaRevision.resultado());
        assertEquals("Llantas. Horquillas: Izquierda doblada. Se revisó con carga", deLaRevision.detalle());
        assertEquals("Manuel Romo", deLaRevision.quien());

        var laRenta = h.eventos().get(2).renta();
        assertEquals("Agroindustrias del Valle", laRenta.cliente());
        assertEquals("CERRADA", laRenta.estado());
        assertEquals("SIN_NOVEDAD", laRenta.salida());
        assertEquals("CON_OBSERVACIONES", laRenta.devolucion());
        assertEquals("Luis Valenzuela", laRenta.entrego());
        assertEquals("Ramón Félix", laRenta.recibio());

        var elMantenimiento = h.eventos().get(3).mantenimiento();
        assertEquals("PREVENTIVO", elMantenimiento.tipo());
        assertEquals("Cambio de aceite", elMantenimiento.motivo());
        assertEquals("Cambió aceite y filtros", elMantenimiento.trabajo());
        assertEquals("Manuel Romo", elMantenimiento.mecanico());
        assertNull(elMantenimiento.revision());
    }

    @Test
    void unMantenimientoDiceQueRevisionLoPidio() {
        Renta renta = renta(22L, "R-1050", "Constructora Yaqui", EstadoRenta.PROGRAMADA,
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 20));
        EquipoRenta enRenta = equipoRenta(102L, renta);
        Revision salida = revision(enRenta, TipoRevision.SALIDA, ResultadoRevision.REQUIERE_MANTENIMIENTO,
                LocalDateTime.of(2026, 12, 8, 10, 0), null, List.of());
        Mantenimiento correctivo = mantenimiento(TipoMantenimiento.CORRECTIVO, "Fuga de aceite",
                LocalDateTime.of(2026, 12, 8, 11, 0), null);
        when(correctivo.getRevision()).thenReturn(salida);
        when(repositorio.mantenimientosDelEquipo(ID)).thenReturn(List.of(correctivo));

        var elMantenimiento = servicio.historial(ID).eventos().get(0).mantenimiento();

        assertEquals("SALIDA", elMantenimiento.revision());
        assertEquals("R-1050", elMantenimiento.rentaFolio());
    }

    @Test
    void unaDevolucionSinNovedadNoEsDanoYLoQueFaltaQuedaPendiente() {
        Renta renta = renta(21L, "R-1040", "Hotel Valle Grande", EstadoRenta.EN_CURSO,
                LocalDate.of(2026, 11, 20), LocalDate.of(2026, 12, 5));
        EquipoRenta enRenta = equipoRenta(101L, renta);
        Revision pendiente = revision(enRenta, TipoRevision.ENTRADA, null, null, null, List.of());
        when(pendiente.getEstado()).thenReturn(EstadoRevision.ASIGNADO);
        Revision sinNovedad = revision(enRenta, TipoRevision.SALIDA, ResultadoRevision.SIN_NOVEDAD,
                LocalDateTime.of(2026, 11, 19, 8, 0), null, List.of());
        when(repositorio.rentasDelEquipo(ID)).thenReturn(List.of(enRenta));
        when(repositorio.revisionesDelEquipo(ID)).thenReturn(List.of(pendiente, sinNovedad));

        HistorialEquipoResponse h = servicio.historial(ID);

        assertEquals(0, h.danos());
        var laRenta = h.eventos().get(0).renta();
        assertEquals("SIN_NOVEDAD", laRenta.salida());
        assertNull(laRenta.devolucion());
        assertNull(laRenta.entrego());
        assertNull(laRenta.recibio());
    }

    @Test
    void unEquipoSinEventosTieneElHistorialVacio() {
        HistorialEquipoResponse h = servicio.historial(ID);

        assertEquals(0, h.rentas() + h.mantenimientos() + h.danos());
        assertEquals(List.of(), h.eventos());
    }

    @Test
    void unEquipoQueNoExisteResponde404() {
        when(repositorio.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> servicio.historial(99L));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        assertThrows(ResponseStatusException.class, () -> servicio.ficha(99L));
    }

    // ===== Ficha =====

    @Test
    void laFichaTraeLaRentaEnLaQueEsta() {
        Renta renta = renta(20L, "R-1035", "Agroindustrias del Valle", EstadoRenta.EN_CURSO,
                LocalDate.of(2026, 11, 23), LocalDate.of(2026, 12, 9));
        EquipoRenta enRenta = equipoRenta(100L, renta);
        when(repositorio.rentasDelEquipo(ID)).thenReturn(List.of(enRenta));

        FichaEquipoResponse ficha = servicio.ficha(ID);

        assertEquals("MTC-03", ficha.numeroUnidad());
        assertEquals("Caterpillar", ficha.marca());
        assertEquals("P3000", ficha.modelo());
        assertEquals("Montacargas", ficha.categoria());
        assertEquals("EN_RENTA", ficha.estado());
        assertEquals("R-1035", ficha.rentaActual().folio());
        assertEquals("Agroindustrias del Valle", ficha.rentaActual().cliente());
        assertEquals(LocalDate.of(2026, 12, 9), ficha.rentaActual().fechaFin());
    }

    @Test
    void unEquipoDadoDeBajaNoTieneRentaActual() {
        when(consultaEquipos.consultar(null, null)).thenReturn(List.of());

        FichaEquipoResponse ficha = servicio.ficha(ID);

        assertEquals(HistorialEquipoService.BAJA, ficha.estado());
        assertNull(ficha.rentaActual());
    }

    // ===== Ayudas =====

    private static Renta renta(Long id, String folio, String empresa, EstadoRenta estado,
                               LocalDate inicio, LocalDate fin) {
        Renta renta = mock(Renta.class);
        Cliente cliente = mock(Cliente.class);
        when(cliente.getEmpresa()).thenReturn(empresa);
        when(renta.getId()).thenReturn(id);
        when(renta.getFolio()).thenReturn(folio);
        when(renta.getCliente()).thenReturn(cliente);
        when(renta.getEstado()).thenReturn(estado);
        when(renta.getFechaInicio()).thenReturn(inicio);
        when(renta.getFechaFin()).thenReturn(fin);
        return renta;
    }

    private static EquipoRenta equipoRenta(Long id, Renta renta) {
        EquipoRenta er = mock(EquipoRenta.class);
        when(er.getId()).thenReturn(id);
        when(er.getRenta()).thenReturn(renta);
        return er;
    }

    private static Revision revision(EquipoRenta er, TipoRevision tipo, ResultadoRevision resultado,
                                     LocalDateTime fin, String notas, List<ValorRevision> valores) {
        Revision revision = mock(Revision.class);
        when(revision.getEquipoRenta()).thenReturn(er);
        when(revision.getTipo()).thenReturn(tipo);
        when(revision.getEstado()).thenReturn(EstadoRevision.COMPLETADA);
        when(revision.getResultado()).thenReturn(resultado);
        when(revision.getFechaFin()).thenReturn(fin);
        when(revision.getFechaProgramada()).thenReturn(LocalDateTime.of(2026, 1, 1, 0, 0));
        when(revision.getNotas()).thenReturn(notas);
        when(revision.getValores()).thenReturn(valores);
        Personal mecanico = personal("Manuel", "Romo");
        when(revision.getMecanico()).thenReturn(mecanico);
        return revision;
    }

    private static ValorRevision valor(String nombre, int orden, EstadoInspeccion estado, String detalle) {
        ValorRevision valor = mock(ValorRevision.class);
        when(valor.getNombre()).thenReturn(nombre);
        when(valor.getOrden()).thenReturn(orden);
        when(valor.getEstado()).thenReturn(estado);
        when(valor.getDetalle()).thenReturn(detalle);
        return valor;
    }

    private static Traslado traslado(Renta renta, TipoTraslado tipo, String nombres, String apellido) {
        Traslado traslado = mock(Traslado.class);
        when(traslado.getRenta()).thenReturn(renta);
        when(traslado.getTipo()).thenReturn(tipo);
        Personal responsable = personal(nombres, apellido);
        when(traslado.getResponsable()).thenReturn(responsable);
        when(traslado.getFechaFinReal()).thenReturn(LocalDateTime.of(2026, 10, 1, 9, 0));
        return traslado;
    }

    private static Mantenimiento mantenimiento(TipoMantenimiento tipo, String falla, LocalDateTime reporte,
                                               String trabajo) {
        TareaMantenimiento tarea = mock(TareaMantenimiento.class);
        when(tarea.getTrabajoRealizado()).thenReturn(trabajo);
        Mantenimiento m = mock(Mantenimiento.class);
        when(m.getId()).thenReturn(5L);
        when(m.getTipo()).thenReturn(tipo);
        when(m.getEstado()).thenReturn(EstadoMantenimiento.COMPLETADO);
        when(m.getDescripcionFalla()).thenReturn(falla);
        when(m.getFechaReporte()).thenReturn(reporte);
        when(m.getTareas()).thenReturn(List.of(tarea));
        Personal mecanico = personal("Manuel", "Romo");
        when(m.getMecanico()).thenReturn(mecanico);
        return m;
    }

    private static Cobro cobro(Renta renta, String concepto, LocalDateTime registradoEn) {
        Usuario usuario = mock(Usuario.class);
        when(usuario.getNombres()).thenReturn("Laura");
        when(usuario.getApellidoPaterno()).thenReturn("Gómez");
        Cobro cobro = mock(Cobro.class);
        when(cobro.getRenta()).thenReturn(renta);
        when(cobro.getConcepto()).thenReturn(concepto);
        when(cobro.getRegistradoEn()).thenReturn(registradoEn);
        when(cobro.getRegistradoPor()).thenReturn(usuario);
        return cobro;
    }

    private static Personal personal(String nombres, String apellido) {
        Personal personal = mock(Personal.class);
        when(personal.getNombres()).thenReturn(nombres);
        when(personal.getApellidoPaterno()).thenReturn(apellido);
        return personal;
    }
}
