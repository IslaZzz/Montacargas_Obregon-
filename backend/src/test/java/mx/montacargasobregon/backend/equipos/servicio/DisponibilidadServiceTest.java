package mx.montacargasobregon.backend.equipos.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import mx.montacargasobregon.backend.equipos.modelo.Categoria;
import mx.montacargasobregon.backend.equipos.modelo.Equipo;
import mx.montacargasobregon.backend.equipos.modelo.EstadoEquipo;
import mx.montacargasobregon.backend.equipos.modelo.Modelo;
import mx.montacargasobregon.backend.equipos.repositorio.DisponibilidadRepository;
import mx.montacargasobregon.backend.rentas.modelo.FaseEquipoRenta;

@ExtendWith(MockitoExtension.class)
class DisponibilidadServiceTest {

    private static final LocalDate DESDE = LocalDate.of(2026, 12, 10);
    private static final LocalDate HASTA = LocalDate.of(2026, 12, 12);

    @Mock
    private DisponibilidadRepository repositorio;

    @InjectMocks
    private DisponibilidadService servicio;

    @Test
    void cuentaLosLibresDeCadaCategoria() {
        Categoria montacargas = categoria(1L, "Montacargas");
        Categoria gruas = categoria(2L, "Grúas");
        when(repositorio.findByEstado(EstadoEquipo.OPERATIVO)).thenReturn(List.of(
                equipo(7L, "MC-07", montacargas), equipo(11L, "MC-11", montacargas), equipo(2L, "GR-02", gruas)));

        assertEquals(Map.of(1L, 2L, 2L, 1L), servicio.libresPorCategoria(DESDE, HASTA));
    }

    @Test
    void unEquipoEnRentaActivaEnEsasFechasNoCuentaComoLibre() {
        Categoria montacargas = categoria(1L, "Montacargas");
        when(repositorio.findByEstado(EstadoEquipo.OPERATIVO)).thenReturn(List.of(
                equipo(7L, "MC-07", montacargas), equipo(11L, "MC-11", montacargas)));
        when(repositorio.idsOcupadosPorRentas(eq(FaseEquipoRenta.EN_REVISION_ENTRADA), anyList(), anyList(),
                eq(DESDE.minusDays(1)), eq(HASTA.plusDays(1)))).thenReturn(List.of(7L));

        assertEquals(Map.of(1L, 1L), servicio.libresPorCategoria(DESDE, HASTA));
    }

    @Test
    void siTodosEstanOcupadosLaCategoriaNoTraeLibres() {
        Categoria montacargas = categoria(1L, "Montacargas");
        when(repositorio.findByEstado(EstadoEquipo.OPERATIVO)).thenReturn(List.of(equipo(7L, "MC-07", montacargas)));
        when(repositorio.idsOcupadosPorRentas(any(), anyList(), anyList(), any(), any())).thenReturn(List.of(7L));

        assertEquals(Map.of(), servicio.libresPorCategoria(DESDE, HASTA));
    }

    private static Categoria categoria(Long id, String nombre) {
        Categoria categoria = new Categoria(nombre);
        ReflectionTestUtils.setField(categoria, "id", id);
        return categoria;
    }

    private static Equipo equipo(Long id, String numeroUnidad, Categoria categoria) {
        Modelo modelo = new Modelo("Modelo " + numeroUnidad, "Toyota", "COD-" + id, null,
                new BigDecimal("500.00"), categoria);
        Equipo equipo = new Equipo(numeroUnidad, "SERIE-" + id, 2022, modelo);
        ReflectionTestUtils.setField(equipo, "id", id);
        return equipo;
    }
}
