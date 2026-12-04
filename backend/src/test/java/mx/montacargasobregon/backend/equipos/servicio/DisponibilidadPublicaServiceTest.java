package mx.montacargasobregon.backend.equipos.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.equipos.dto.CategoriaLibreResponse;
import mx.montacargasobregon.backend.equipos.modelo.Categoria;

@ExtendWith(MockitoExtension.class)
class DisponibilidadPublicaServiceTest {

    private static final LocalDate DESDE = LocalDate.of(2026, 12, 10);
    private static final LocalDate HASTA = LocalDate.of(2026, 12, 12);

    @Mock
    private CategoriaService categorias;

    @Mock
    private DisponibilidadService disponibilidad;

    @InjectMocks
    private DisponibilidadPublicaService servicio;

    private void conCategorias() {
        when(categorias.listar()).thenReturn(List.of(
                categoria(2L, "Grúas"), categoria(4L, "Maniobras"), categoria(1L, "Montacargas")));
    }

    @Test
    void agrupaPorCategoriaConSuCantidadLibre() {
        conCategorias();
        when(disponibilidad.libresPorCategoria(DESDE, HASTA)).thenReturn(Map.of(1L, 3L, 2L, 1L));

        assertEquals(List.of(
                new CategoriaLibreResponse(2L, "Grúas", 1),
                new CategoriaLibreResponse(4L, "Maniobras", 0),
                new CategoriaLibreResponse(1L, "Montacargas", 3)),
                servicio.consultar(DESDE, HASTA, null));
    }

    @Test
    void conCategoriasElegidasSoloRegresaEsas() {
        conCategorias();
        when(disponibilidad.libresPorCategoria(DESDE, HASTA)).thenReturn(Map.of(1L, 3L, 2L, 1L));

        assertEquals(List.of(
                new CategoriaLibreResponse(2L, "Grúas", 1),
                new CategoriaLibreResponse(1L, "Montacargas", 3)),
                servicio.consultar(DESDE, HASTA, List.of(1L, 2L)));
    }

    @Test
    void sinFechasResponde400() {
        assertFechaInvalida(null, HASTA, "Elige la fecha de entrega y la de recolección");
        assertFechaInvalida(DESDE, null, "Elige la fecha de entrega y la de recolección");
    }

    @Test
    void laRecoleccionDebeSerDespuesDeLaEntrega() {
        assertFechaInvalida(DESDE, DESDE, "La recolección debe ser después de la entrega");
        assertFechaInvalida(HASTA, DESDE, "La recolección debe ser después de la entrega");
    }

    private void assertFechaInvalida(LocalDate desde, LocalDate hasta, String mensaje) {
        var error = assertThrows(ResponseStatusException.class, () -> servicio.consultar(desde, hasta, null));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals(mensaje, error.getReason());
        verifyNoInteractions(disponibilidad);
    }

    private static Categoria categoria(Long id, String nombre) {
        Categoria categoria = new Categoria(nombre);
        ReflectionTestUtils.setField(categoria, "id", id);
        return categoria;
    }
}
