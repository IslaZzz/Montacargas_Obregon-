package mx.montacargasobregon.backend.equipos.controlador;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.hasKey;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.equipos.dto.CategoriaLibreResponse;
import mx.montacargasobregon.backend.equipos.modelo.Categoria;
import mx.montacargasobregon.backend.equipos.servicio.CategoriaService;
import mx.montacargasobregon.backend.equipos.servicio.DisponibilidadPublicaService;
import mx.montacargasobregon.backend.sesion.SeguridadConfig;
import mx.montacargasobregon.backend.sesion.servicio.SesionService;
import mx.montacargasobregon.backend.usuarios.repositorio.UsuarioRepository;

@WebMvcTest(DisponibilidadPublicaController.class)
@Import({SeguridadConfig.class, SesionService.class})
class DisponibilidadPublicaControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CategoriaService categorias;

    @MockitoBean
    private DisponibilidadPublicaService disponibilidad;

    @MockitoBean
    private UsuarioRepository usuarios;

    @Test
    void laDisponibilidadRespondeSinSesionYSoloTraeCategoriaYCantidad() throws Exception {
        when(disponibilidad.consultar(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12), List.of(1L, 2L)))
                .thenReturn(List.of(new CategoriaLibreResponse(1L, "Montacargas", 3),
                        new CategoriaLibreResponse(2L, "Grúas", 0)));

        mvc.perform(get("/api/publico/disponibilidad")
                        .param("desde", "2026-12-10").param("hasta", "2026-12-12").param("categoriaIds", "1", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0]", aMapWithSize(3)))
                .andExpect(jsonPath("$[0]", hasKey("categoriaId")))
                .andExpect(jsonPath("$[0]", hasKey("categoria")))
                .andExpect(jsonPath("$[0].libres").value(3))
                .andExpect(jsonPath("$[1].libres").value(0));
    }

    @Test
    void lasCategoriasRespondenSinSesionYSoloTraenIdYNombre() throws Exception {
        Categoria montacargas = new Categoria("Montacargas");
        ReflectionTestUtils.setField(montacargas, "id", 1L);
        when(categorias.listar()).thenReturn(List.of(montacargas));

        mvc.perform(get("/api/publico/categorias"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]", aMapWithSize(2)))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].nombre").value("Montacargas"));
    }

    @Test
    void fechasInvalidasResponden400ConElMensaje() throws Exception {
        when(disponibilidad.consultar(any(), any(), any())).thenThrow(new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "La recolección debe ser después de la entrega"));

        mvc.perform(get("/api/publico/disponibilidad").param("desde", "2026-12-12").param("hasta", "2026-12-10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("La recolección debe ser después de la entrega"));
    }

    @Test
    void elRestoDeLaApiSiguePidiendoSesion() throws Exception {
        for (String ruta : new String[] {"/api/categorias", "/api/disponibilidad", "/api/equipos",
                "/api/publico/otra", "/api/publico/categorias/1"}) {
            mvc.perform(get(ruta))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.mensaje").value("Inicia sesión para continuar"));
        }
        mvc.perform(post("/api/publico/disponibilidad")).andExpect(status().isUnauthorized());
    }
}
