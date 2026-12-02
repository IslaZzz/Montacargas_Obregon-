package mx.montacargasobregon.backend.cobros.controlador;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import mx.montacargasobregon.backend.cobros.dto.CobroResponse;
import mx.montacargasobregon.backend.cobros.dto.CobrosResponse;
import mx.montacargasobregon.backend.cobros.dto.RegistrarCobroRequest;
import mx.montacargasobregon.backend.cobros.servicio.CobroService;
import mx.montacargasobregon.backend.rentas.modelo.EstadoRenta;
import mx.montacargasobregon.backend.sesion.SeguridadConfig;
import mx.montacargasobregon.backend.sesion.controlador.SesionController;
import mx.montacargasobregon.backend.sesion.servicio.SesionService;
import mx.montacargasobregon.backend.usuarios.TipoUsuario;
import mx.montacargasobregon.backend.usuarios.Usuario;
import mx.montacargasobregon.backend.usuarios.repositorio.UsuarioRepository;
import mx.montacargasobregon.backend.utils.ManejadorErrores;

@WebMvcTest({CobroController.class, SesionController.class})
@Import({SeguridadConfig.class, SesionService.class, ManejadorErrores.class})
class CobroControllerTest {

    private static final String AUXILIAR = "daniela.felix@montacargasobregon.mx";
    private static final String GERENTE = "patricia.romero@montacargasobregon.mx";
    private static final String CLAVE = "Clave-de-prueba1";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private CobroService cobroService;

    @MockitoBean
    private UsuarioRepository usuarios;

    @BeforeEach
    void setUp() {
        String cifrada = new BCryptPasswordEncoder(4).encode(CLAVE);
        when(usuarios.findByCorreoIgnoreCase(AUXILIAR)).thenReturn(Optional.of(new Usuario(
                "AUX-01", "Daniela", "Félix", "Moreno", AUXILIAR, cifrada, TipoUsuario.AUXILIAR)));
        when(usuarios.findByCorreoIgnoreCase(GERENTE)).thenReturn(Optional.of(new Usuario(
                "GER-01", "Patricia", "Romero", "Soto", GERENTE, cifrada, TipoUsuario.GERENTE)));
    }

    private MockHttpSession entrar(String correo) throws Exception {
        return (MockHttpSession) mvc.perform(post("/api/sesion").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"" + correo + "\",\"contrasena\":\"" + CLAVE + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);
    }

    private static MockHttpSession sesionConRol(String correo, String rol) {
        MockHttpSession session = new MockHttpSession();
        var auth = new UsernamePasswordAuthenticationToken(
                correo, "N/A", List.of(new SimpleGrantedAuthority("ROLE_" + rol)));
        session.setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(auth));
        return session;
    }

    @Test
    void postCobros_conGerente_responde201() throws Exception {
        MockHttpSession sesion = entrar(GERENTE);
        CobroResponse creado = new CobroResponse(
                10L, 20L, 5L, "MC-040", "Toyota 8FBE30", "Horquilla doblada",
                new BigDecimal("3500.00"), LocalDate.of(2026, 8, 21),
                "Patricia Romero", TipoUsuario.GERENTE, LocalDateTime.of(2026, 8, 21, 10, 0));
        when(cobroService.registrar(eq(20L), any(RegistrarCobroRequest.class), eq(GERENTE)))
                .thenReturn(creado);

        mvc.perform(post("/api/rentas/20/cobros")
                        .session(sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipoId\":5,\"concepto\":\"Horquilla doblada\",\"monto\":3500.00,\"fecha\":\"2026-08-21\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.numeroUnidad").value("MC-040"))
                .andExpect(jsonPath("$.registradoPor").value("Patricia Romero"));
    }

    @Test
    void postCobros_conAuxiliar_responde201() throws Exception {
        MockHttpSession sesion = entrar(AUXILIAR);
        CobroResponse creado = new CobroResponse(
                11L, 20L, 5L, "MC-040", "Toyota 8FBE30", "Llanta ponchada",
                new BigDecimal("1200.00"), LocalDate.of(2026, 8, 21),
                "Daniela Félix", TipoUsuario.AUXILIAR, LocalDateTime.of(2026, 8, 21, 10, 5));
        when(cobroService.registrar(eq(20L), any(RegistrarCobroRequest.class), eq(AUXILIAR)))
                .thenReturn(creado);

        mvc.perform(post("/api/rentas/20/cobros")
                        .session(sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipoId\":5,\"concepto\":\"Llanta ponchada\",\"monto\":1200.00,\"fecha\":\"2026-08-21\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.rolRegistradoPor").value("AUXILIAR"));
    }

    @Test
    void postCobros_sinAutenticacion_responde401() throws Exception {
        mvc.perform(post("/api/rentas/20/cobros")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipoId\":5,\"concepto\":\"Daño\",\"monto\":500.00,\"fecha\":\"2026-08-21\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Inicia sesión para continuar"));

        verifyNoInteractions(cobroService);
    }

    @Test
    void postCobros_conRolNoAutorizado_responde403() throws Exception {
        MockHttpSession sesionOperador = sesionConRol("operador@montacargasobregon.mx", "OPERADOR");

        mvc.perform(post("/api/rentas/20/cobros")
                        .session(sesionOperador)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipoId\":5,\"concepto\":\"Daño\",\"monto\":500.00,\"fecha\":\"2026-08-21\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("No tienes permiso para hacer esto"));

        verifyNoInteractions(cobroService);
    }

    @Test
    void postCobros_datosInvalidos_responde400ConErroresPorCampo() throws Exception {
        MockHttpSession sesion = entrar(AUXILIAR);

        mvc.perform(post("/api/rentas/20/cobros")
                        .session(sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipoId\":5,\"concepto\":\"Daño\",\"monto\":0,\"fecha\":\"2026-08-21\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.monto").exists());

        mvc.perform(post("/api/rentas/20/cobros")
                        .session(sesion)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"equipoId\":5,\"concepto\":\"\",\"monto\":null,\"fecha\":\"2026-08-21\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.concepto").exists())
                .andExpect(jsonPath("$.errores.monto").exists());

        verifyNoInteractions(cobroService);
    }

    @Test
    void getCobros_autenticado_responde200() throws Exception {
        MockHttpSession sesion = entrar(AUXILIAR);
        when(cobroService.listarPorRenta(20L)).thenReturn(
                new CobrosResponse(20L, "R-3099", "Constructora del Yaqui", EstadoRenta.CERRADA, List.of()));

        mvc.perform(get("/api/rentas/20/cobros").session(sesion))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.folio").value("R-3099"));
    }
}
