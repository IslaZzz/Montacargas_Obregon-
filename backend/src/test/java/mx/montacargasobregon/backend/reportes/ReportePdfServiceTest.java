package mx.montacargasobregon.backend.reportes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import mx.montacargasobregon.backend.reportes.ReporteEquipos.PorCategoria;
import mx.montacargasobregon.backend.reportes.ReporteRentas.PorMes;

class ReportePdfServiceTest {

    private static final Periodo OCTUBRE = Periodo.de("2026-10-01", "2026-10-31");
    private static final LocalDate HOY = LocalDate.of(2026, 11, 2);

    private final ReportePdfService pdf = new ReportePdfService();

    @Test
    void armaElPdfDeEquiposConSuGrafica() {
        ReporteEquipos reporte = new ReporteEquipos(OCTUBRE.desde(), OCTUBRE.hasta(), null, 5, 2, 3, 1, 1, 1, 40,
                List.of(new PorCategoria("Montacargas", 2, 3, 67), new PorCategoria("Grúa", 0, 2, 0)));

        assertEsPdf(pdf.equipos(reporte, OCTUBRE, HOY));
    }

    @Test
    void armaElPdfDeEquiposSinEquipos() {
        ReporteEquipos vacio = new ReporteEquipos(OCTUBRE.desde(), OCTUBRE.hasta(), "Patín", 0, 0, 0, 0, 0, 0, 0,
                List.of());

        assertEsPdf(pdf.equipos(vacio, OCTUBRE, HOY));
    }

    @Test
    void armaElPdfDeRentas() {
        List<PorMes> meses = List.of(new PorMes("2026-05", "may 2026", 1), new PorMes("2026-06", "jun 2026", 0),
                new PorMes("2026-07", "jul 2026", 4), new PorMes("2026-08", "ago 2026", 2),
                new PorMes("2026-09", "sep 2026", 7), new PorMes("2026-10", "oct 2026", 3));
        ReporteRentas reporte = new ReporteRentas(OCTUBRE.desde(), OCTUBRE.hasta(), 5, 1, 1, 2, 1, meses);

        assertEsPdf(pdf.rentas(reporte, OCTUBRE, HOY));
    }

    @Test
    void elEjeTerminaEnUnNumeroRedondo() {
        assertEquals(4, ReportePdfService.escala(0));
        assertEquals(4, ReportePdfService.escala(3));
        assertEquals(8, ReportePdfService.escala(7));
        assertEquals(20, ReportePdfService.escala(17));
        assertEquals(40, ReportePdfService.escala(21));
        assertEquals(80, ReportePdfService.escala(75));
        assertEquals(200, ReportePdfService.escala(130));
    }

    private static void assertEsPdf(byte[] contenido) {
        assertTrue(contenido.length > 1000, "el PDF salió vacío");
        assertEquals("%PDF", new String(contenido, 0, 4, StandardCharsets.ISO_8859_1));
    }
}
