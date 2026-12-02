package mx.montacargasobregon.backend.rentas.historial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class HistorialRentasServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 1);

    @Mock
    private HistorialRentasRepository repositorio;

    private HistorialRentasService servicio;

    @BeforeEach
    void preparar() {
        servicio = new HistorialRentasService(repositorio);
    }

    @Test
    void sinMesUsaElMesEnCursoDeInicioAFin() {
        when(repositorio.equiposRentadosEntre(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of());
        when(repositorio.equiposDeLaFlotilla()).thenReturn(List.of());

        ResumenMesResponse resumen = servicio.resumen(null, HOY);

        assertEquals("2026-12", resumen.mes());
        verify(repositorio).equiposRentadosEntre(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
    }

    @Test
    void cuentaLosRentadosYLosQueNoSalieron() {
        when(repositorio.equiposRentadosEntre(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of(1L, 2L, 3L));
        when(repositorio.equiposDeLaFlotilla()).thenReturn(List.of(1L, 2L, 3L, 4L, 5L));

        ResumenMesResponse resumen = servicio.resumen("2026-11", HOY);

        assertEquals("2026-11", resumen.mes());
        assertEquals(3, resumen.enRenta());
        assertEquals(2, resumen.disponibles());
    }

    @Test
    void unEquipoDadoDeBajaCuentaComoRentadoPeroNoComoDisponible() {
        // El 9 se rentó en el mes y después se dio de baja: ya no está en la flotilla
        when(repositorio.equiposRentadosEntre(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of(1L, 9L));
        when(repositorio.equiposDeLaFlotilla()).thenReturn(List.of(1L, 2L));

        ResumenMesResponse resumen = servicio.resumen("2026-11", HOY);

        assertEquals(2, resumen.enRenta());
        assertEquals(1, resumen.disponibles());
    }

    @Test
    void febreroBisiestoTermina29() {
        when(repositorio.equiposRentadosEntre(LocalDate.of(2028, 2, 1), LocalDate.of(2028, 2, 29)))
                .thenReturn(List.of());
        when(repositorio.equiposDeLaFlotilla()).thenReturn(List.of(1L));

        ResumenMesResponse resumen = servicio.resumen(" 2028-02 ", HOY);

        assertEquals(0, resumen.enRenta());
        assertEquals(1, resumen.disponibles());
    }

    @Test
    void unMesMalEscritoResponde400SinConsultar() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.resumen("diciembre", HOY));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(repositorio);
    }
}
