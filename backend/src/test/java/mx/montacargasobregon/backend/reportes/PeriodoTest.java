package mx.montacargasobregon.backend.reportes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class PeriodoTest {

    @Test
    void unMesCompletoSeNombraPorElMes() {
        Periodo octubre = Periodo.de("2026-10-01", "2026-10-31");

        assertTrue(octubre.esMesCompleto());
        assertEquals("OCTUBRE 2026", octubre.titulo());
        assertEquals("Octubre2026", octubre.paraArchivo());
    }

    @Test
    void unRangoLibreSeNombraPorSusFechas() {
        Periodo rango = Periodo.de(" 2026-10-05 ", "2026-11-15");

        assertFalse(rango.esMesCompleto());
        assertEquals("5 OCT 2026 AL 15 NOV 2026", rango.titulo());
        assertEquals("2026-10-05_2026-11-15", rango.paraArchivo());
        assertEquals(LocalDate.of(2026, 11, 16).atStartOfDay(), rango.finExclusivo());
    }

    @Test
    void unAnioCompletoSiSePuede() {
        Periodo anio = Periodo.de("2028-01-01", "2028-12-31"); // 366 días: 2028 es bisiesto

        assertEquals(LocalDate.of(2028, 12, 31), anio.hasta());
    }

    @Test
    void rechazaFechasFaltantesMalEscritasInvertidasOMasDeUnAnio() {
        assertError("Elige las fechas Desde y Hasta del reporte", null, "2026-10-31");
        assertError("Elige las fechas Desde y Hasta del reporte", "2026-10-01", " ");
        assertError("Las fechas deben tener el formato AAAA-MM-DD, por ejemplo 2026-10-01", "01/10/2026", "2026-10-31");
        assertError("La fecha Desde no puede ser después de la fecha Hasta", "2026-11-01", "2026-10-31");
        assertError("El reporte puede abarcar como máximo un año", "2026-01-01", "2027-01-02");
    }

    private static void assertError(String mensaje, String desde, String hasta) {
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> Periodo.de(desde, hasta));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals(mensaje, error.getReason());
    }
}
