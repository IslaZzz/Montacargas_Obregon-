package mx.montacargasobregon.backend.reportes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.equipos.modelo.Categoria;
import mx.montacargasobregon.backend.equipos.modelo.Equipo;
import mx.montacargasobregon.backend.equipos.modelo.EstadoEquipo;
import mx.montacargasobregon.backend.equipos.modelo.Modelo;
import mx.montacargasobregon.backend.rentas.modelo.EstadoRenta;
import mx.montacargasobregon.backend.reportes.ReporteEquipos.PorCategoria;
import mx.montacargasobregon.backend.reportes.ReporteRepository.RentaDelPeriodo;
import mx.montacargasobregon.backend.reportes.ReporteRepository.RentasDeEquipo;

@ExtendWith(MockitoExtension.class)
class ReporteServiceTest {

    private static final Periodo OCTUBRE = Periodo.de("2026-10-01", "2026-10-31");

    @Mock
    private ReporteRepository repositorio;

    private ReporteService servicio;
    private Categoria montacargas;
    private Categoria gruas;

    @BeforeEach
    void preparar() {
        servicio = new ReporteService(repositorio);
        montacargas = categoria(1L, "Montacargas");
        gruas = categoria(2L, "Grúa");
    }

    // ===== Reporte de equipos =====

    @Test
    void cadaEquipoCuentaUnaSolaVezRentadoMantenimientoFueraODisponible() {
        Equipo rentado = equipo(1L, montacargas, EstadoEquipo.OPERATIVO);
        Equipo rentadoYEnMantenimiento = equipo(2L, montacargas, EstadoEquipo.EN_MANTENIMIENTO);
        Equipo soloMantenimiento = equipo(3L, montacargas, EstadoEquipo.OPERATIVO);
        Equipo fuera = equipo(4L, gruas, EstadoEquipo.FUERA_SERVICIO);
        Equipo disponible = equipo(5L, gruas, EstadoEquipo.OPERATIVO);
        when(repositorio.equiposRentadosEntre(OCTUBRE.desde(), OCTUBRE.hasta())).thenReturn(List.of(1L, 2L));
        when(repositorio.equiposEnMantenimientoEntre(OCTUBRE.inicio(), OCTUBRE.finExclusivo()))
                .thenReturn(List.of(2L, 3L));
        when(repositorio.equiposDelReporte(Set.of(1L, 2L)))
                .thenReturn(List.of(rentado, rentadoYEnMantenimiento, soloMantenimiento, fuera, disponible));

        ReporteEquipos r = servicio.equipos(OCTUBRE, null);

        assertNull(r.categoria());
        assertEquals(5, r.total());
        assertEquals(2, r.rentados());
        assertEquals(3, r.inactivos());
        assertEquals(1, r.enMantenimiento());
        assertEquals(1, r.fueraDeServicio());
        assertEquals(1, r.disponibles());
        assertEquals(40, r.ocupacion());
        // La categoría más rentada va primero
        assertEquals(List.of(new PorCategoria("Montacargas", 2, 3, 67), new PorCategoria("Grúa", 0, 2, 0)),
                r.categorias());
    }

    @Test
    void conCategoriaSoloCuentaLosDeEsaCategoria() {
        when(repositorio.nombreDeCategoria(2L)).thenReturn(Optional.of("Grúa"));
        when(repositorio.equiposRentadosEntre(any(), any())).thenReturn(List.of(1L));
        when(repositorio.equiposEnMantenimientoEntre(any(), any())).thenReturn(List.of());
        when(repositorio.equiposDelReporte(Set.of(1L))).thenReturn(List.of(
                equipo(1L, montacargas, EstadoEquipo.OPERATIVO),
                equipo(4L, gruas, EstadoEquipo.OPERATIVO)));

        ReporteEquipos r = servicio.equipos(OCTUBRE, 2L);

        assertEquals("Grúa", r.categoria());
        assertEquals(1, r.total());
        assertEquals(0, r.rentados());
        assertEquals(1, r.disponibles());
        assertEquals(List.of(new PorCategoria("Grúa", 0, 1, 0)), r.categorias());
    }

    @Test
    void sinRentadosBuscaSoloLaFlotillaYNoTruenaPorPorcentajes() {
        when(repositorio.equiposRentadosEntre(any(), any())).thenReturn(List.of());
        when(repositorio.equiposEnMantenimientoEntre(any(), any())).thenReturn(List.of());
        when(repositorio.equiposDelReporte(List.of(-1L))).thenReturn(List.of());

        ReporteEquipos r = servicio.equipos(OCTUBRE, null);

        assertEquals(0, r.total());
        assertEquals(0, r.ocupacion());
        verify(repositorio).equiposDelReporte(List.of(-1L));
    }

    @Test
    void unaCategoriaQueNoExisteResponde404() {
        when(repositorio.nombreDeCategoria(99L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.equipos(OCTUBRE, 99L));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    // ===== Reporte de rentas =====

    @Test
    void cuentaLasRentasPorEstadoYLasQueIniciaronCadaMes() {
        when(repositorio.rentasEntre(OCTUBRE.desde(), OCTUBRE.hasta())).thenReturn(List.of(
                new RentaDelPeriodo(EstadoRenta.CERRADA, LocalDate.of(2026, 9, 20)),
                new RentaDelPeriodo(EstadoRenta.CERRADA, LocalDate.of(2026, 10, 3)),
                new RentaDelPeriodo(EstadoRenta.EN_CURSO, LocalDate.of(2026, 10, 20)),
                new RentaDelPeriodo(EstadoRenta.PROGRAMADA, LocalDate.of(2026, 10, 30)),
                new RentaDelPeriodo(EstadoRenta.CANCELADA, LocalDate.of(2026, 10, 9))));
        // La gráfica va de mayo a octubre
        when(repositorio.iniciosDeRentaEntre(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 10, 31)))
                .thenReturn(List.of(LocalDate.of(2026, 5, 2), LocalDate.of(2026, 9, 20),
                        LocalDate.of(2026, 10, 3), LocalDate.of(2026, 10, 20), LocalDate.of(2026, 10, 30)));

        ReporteRentas r = servicio.rentas(OCTUBRE);

        assertEquals(5, r.total());
        assertEquals(1, r.programadas());
        assertEquals(1, r.enCurso());
        assertEquals(2, r.finalizadas());
        assertEquals(1, r.canceladas());
        assertEquals(6, r.porMes().size());
        // F-90: de mayo a septiembre son contexto; octubre es el periodo
        assertEquals(new ReporteRentas.PorMes("2026-05", "may 2026", 1, false), r.porMes().get(0));
        assertEquals(new ReporteRentas.PorMes("2026-08", "ago 2026", 0, false), r.porMes().get(3));
        assertEquals(new ReporteRentas.PorMes("2026-10", "oct 2026", 3, true), r.porMes().get(5));
        // Sin rentas por equipo no hay equipo más rentado
        assertNull(r.masRentado());
    }

    @Test
    void lasGananciasSumanLosPagosYLosCobrosDelPeriodo() {
        when(repositorio.rentasEntre(any(), any())).thenReturn(List.of());
        when(repositorio.iniciosDeRentaEntre(any(), any())).thenReturn(List.of());
        when(repositorio.pagosEntre(OCTUBRE.desde(), OCTUBRE.hasta())).thenReturn(new BigDecimal("12500.00"));
        when(repositorio.cobrosEntre(OCTUBRE.desde(), OCTUBRE.hasta())).thenReturn(new BigDecimal("3500.00"));

        ReporteRentas r = servicio.rentas(OCTUBRE);

        assertEquals(new BigDecimal("12500.00"), r.ganancias().pagos());
        assertEquals(new BigDecimal("3500.00"), r.ganancias().cobros());
        assertEquals(new BigDecimal("16000.00"), r.ganancias().total());
    }

    @Test
    void elEquipoMasRentadoEsElPrimeroYSeCuentanLosEmpatados() {
        when(repositorio.rentasEntre(any(), any())).thenReturn(List.of());
        when(repositorio.iniciosDeRentaEntre(any(), any())).thenReturn(List.of());
        when(repositorio.rentasPorEquipoEntre(OCTUBRE.desde(), OCTUBRE.hasta())).thenReturn(List.of(
                new RentasDeEquipo("MC-07", "Toyota", "8FGU25", 3),
                new RentasDeEquipo("MC-11", "Toyota", "8FBE30", 3),
                new RentasDeEquipo("GR-02", "Genie", "GTH", 1)));

        ReporteRentas r = servicio.rentas(OCTUBRE);

        assertEquals(new ReporteRentas.EquipoMasRentado("MC-07", "Toyota 8FGU25", 3, 1), r.masRentado());
    }

    @Test
    void conUnAnioLaGraficaMuestraSusDoceMeses() {
        Periodo anio = Periodo.de("2026-01-01", "2026-12-31");
        when(repositorio.rentasEntre(any(), any())).thenReturn(List.of());
        when(repositorio.iniciosDeRentaEntre(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(LocalDate.of(2026, 3, 9)));

        ReporteRentas r = servicio.rentas(anio);

        assertEquals(12, r.porMes().size());
        assertEquals("2026-01", r.porMes().get(0).mes());
        assertEquals(1, r.porMes().get(2).rentas());
    }

    @Test
    void laGraficaCruzaDeAnio() {
        Periodo febrero = Periodo.de("2027-02-01", "2027-02-28");
        when(repositorio.rentasEntre(any(), any())).thenReturn(List.of());
        when(repositorio.iniciosDeRentaEntre(LocalDate.of(2026, 9, 1), LocalDate.of(2027, 2, 28)))
                .thenReturn(List.of());

        ReporteRentas r = servicio.rentas(febrero);

        assertEquals(0, r.total());
        assertEquals("2026-09", r.porMes().get(0).mes());
        assertEquals("feb 2027", r.porMes().get(5).nombre());
    }

    // ===== Ayudas =====

    private static Categoria categoria(Long id, String nombre) {
        Categoria categoria = new Categoria(nombre);
        ReflectionTestUtils.setField(categoria, "id", id);
        return categoria;
    }

    private static Equipo equipo(Long id, Categoria categoria, EstadoEquipo estado) {
        Modelo modelo = new Modelo("Modelo " + id, "Marca", "COD-" + id, null, new BigDecimal("500.00"), categoria);
        Equipo equipo = new Equipo("EQ-" + id, "SERIE-" + id, 2022, modelo);
        ReflectionTestUtils.setField(equipo, "id", id);
        equipo.cambiarEstado(estado);
        return equipo;
    }
}