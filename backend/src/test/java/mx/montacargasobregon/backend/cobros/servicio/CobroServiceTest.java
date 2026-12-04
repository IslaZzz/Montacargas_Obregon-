package mx.montacargasobregon.backend.cobros.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.cobros.dto.CobroResponse;
import mx.montacargasobregon.backend.cobros.dto.CobrosResponse;
import mx.montacargasobregon.backend.cobros.dto.RegistrarCobroRequest;
import mx.montacargasobregon.backend.cobros.modelo.Cobro;
import mx.montacargasobregon.backend.cobros.repositorio.CobroRepository;
import mx.montacargasobregon.backend.equipos.modelo.Categoria;
import mx.montacargasobregon.backend.equipos.modelo.Equipo;
import mx.montacargasobregon.backend.equipos.modelo.Modelo;
import mx.montacargasobregon.backend.rentas.RentaDePrueba;
import mx.montacargasobregon.backend.rentas.modelo.EstadoRenta;
import mx.montacargasobregon.backend.rentas.modelo.FaseEquipoRenta;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.rentas.repositorio.RentaRepository;
import mx.montacargasobregon.backend.usuarios.TipoUsuario;
import mx.montacargasobregon.backend.usuarios.Usuario;
import mx.montacargasobregon.backend.usuarios.repositorio.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class CobroServiceTest {

    @Mock
    private CobroRepository cobroRepository;

    @Mock
    private RentaRepository rentaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    private CobroService servicio;

    private Renta renta;
    private Equipo mc030;
    private Equipo mc031Cancelado;
    private Equipo otroEquipo;
    private Usuario gerente;
    private Usuario auxiliar;

    @BeforeEach
    void setUp() {
        servicio = new CobroService(cobroRepository, rentaRepository, usuarioRepository);

        Cliente cliente = new Cliente("Laura", "Méndez", null, "Constructora del Yaqui",
                "6441000002", "obra@constructorayaqui.mx", LocalDate.of(2026, 1, 1));
        renta = RentaDePrueba.nueva("R-3099", cliente, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 15),
                "Calle 200 s/n", "Laura Méndez", "6441000002");
        ReflectionTestUtils.setField(renta, "id", 20L);

        Modelo modelo = new Modelo("H50FT", "H50FT", "Hyster", null, new BigDecimal("1900"),
                new Categoria("Montacargas"));
        mc030 = new Equipo("MC-030", "SN-030", 2021, modelo);
        ReflectionTestUtils.setField(mc030, "id", 5L);
        mc031Cancelado = new Equipo("MC-031", "SN-031", 2021, modelo);
        ReflectionTestUtils.setField(mc031Cancelado, "id", 6L);
        otroEquipo = new Equipo("MC-099", "SN-099", 2021, modelo);
        ReflectionTestUtils.setField(otroEquipo, "id", 99L);

        renta.agregarEquipo(mc030).cambiarFase(FaseEquipoRenta.COMPLETADO);
        renta.agregarEquipo(mc031Cancelado).cambiarFase(FaseEquipoRenta.CANCELADO);

        gerente = new Usuario("GER-01", "Patricia", "Romero", "Soto",
                "patricia.romero@montacargasobregon.mx", "hash", TipoUsuario.GERENTE);
        ReflectionTestUtils.setField(gerente, "id", 1L);

        auxiliar = new Usuario("AUX-01", "Daniela", "Félix", "Moreno",
                "daniela.felix@montacargasobregon.mx", "hash", TipoUsuario.AUXILIAR);
        ReflectionTestUtils.setField(auxiliar, "id", 2L);
    }

    @Test
    void registrar_enRentaCerrada_guardaCobroYConservaEstadoCerrada() {
        renta.cambiarEstado(EstadoRenta.CERRADA);
        when(usuarioRepository.findByCorreoIgnoreCase(auxiliar.getCorreo())).thenReturn(Optional.of(auxiliar));
        when(rentaRepository.findById(20L)).thenReturn(Optional.of(renta));
        when(cobroRepository.save(any(Cobro.class))).thenAnswer(inv -> {
            Cobro c = inv.getArgument(0);
            ReflectionTestUtils.setField(c, "id", 10L);
            return c;
        });

        CobroResponse res = servicio.registrar(20L,
                new RegistrarCobroRequest(5L, "Reposición de horquilla doblada",
                        new BigDecimal("3500.00"), LocalDate.of(2026, 8, 21)),
                auxiliar.getCorreo());

        assertEquals(10L, res.id());
        assertEquals(20L, res.rentaId());
        assertEquals(5L, res.equipoId());
        assertEquals("MC-030", res.numeroUnidad());
        assertEquals("Reposición de horquilla doblada", res.concepto());
        assertEquals(new BigDecimal("3500.00"), res.monto());
        assertEquals(LocalDate.of(2026, 8, 21), res.fecha());
        assertEquals("Daniela Félix", res.registradoPor());
        assertEquals(TipoUsuario.AUXILIAR, res.rolRegistradoPor());
        assertNotNull(res.registradoEn());
        assertEquals(EstadoRenta.CERRADA, renta.getEstado());
    }

    @Test
    void registrar_conGerente_responde403SinGuardar() {
        // HU17, criterio 9: solo el auxiliar registra cobros
        renta.cambiarEstado(EstadoRenta.EN_CURSO);
        when(usuarioRepository.findByCorreoIgnoreCase(gerente.getCorreo())).thenReturn(Optional.of(gerente));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> servicio.registrar(20L, new RegistrarCobroRequest(5L, "Cambio de manguera hidráulica",
                        new BigDecimal("1800.50"), LocalDate.of(2026, 8, 10)), gerente.getCorreo()));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(cobroRepository, never()).save(any(Cobro.class));
    }

    @Test
    void registrar_enRentaEnCurso_conAuxiliar_guardaCobro() {
        renta.cambiarEstado(EstadoRenta.EN_CURSO);
        when(usuarioRepository.findByCorreoIgnoreCase(auxiliar.getCorreo())).thenReturn(Optional.of(auxiliar));
        when(rentaRepository.findById(20L)).thenReturn(Optional.of(renta));
        when(cobroRepository.save(any(Cobro.class))).thenAnswer(inv -> {
            Cobro c = inv.getArgument(0);
            ReflectionTestUtils.setField(c, "id", 11L);
            return c;
        });

        CobroResponse res = servicio.registrar(20L,
                new RegistrarCobroRequest(5L, "Cambio de manguera hidráulica",
                        new BigDecimal("1800.50"), LocalDate.of(2026, 8, 10)),
                auxiliar.getCorreo());

        assertEquals(11L, res.id());
        assertEquals("Daniela Félix", res.registradoPor());
        assertEquals(EstadoRenta.EN_CURSO, renta.getEstado());
    }

    @Test
    void registrar_mismoConceptoParaElMismoEquipo_responde409() {
        renta.cambiarEstado(EstadoRenta.CERRADA);
        when(usuarioRepository.findByCorreoIgnoreCase(auxiliar.getCorreo())).thenReturn(Optional.of(auxiliar));
        when(rentaRepository.findById(20L)).thenReturn(Optional.of(renta));
        when(cobroRepository.existsByRentaIdAndEquipoIdAndConceptoIgnoreCase(20L, 5L, "Horquilla doblada"))
                .thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> servicio.registrar(20L, new RegistrarCobroRequest(5L, "Horquilla doblada",
                        new BigDecimal("3500.00"), LocalDate.of(2026, 8, 21)), auxiliar.getCorreo()));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("Ya hay un cobro de MC-030 con ese concepto en esta renta.", ex.getReason());
        verify(cobroRepository, never()).save(any(Cobro.class));
    }

    @Test
    void registrar_montoConMasDeDosDecimales_responde400() {
        renta.cambiarEstado(EstadoRenta.CERRADA);
        when(usuarioRepository.findByCorreoIgnoreCase(auxiliar.getCorreo())).thenReturn(Optional.of(auxiliar));
        when(rentaRepository.findById(20L)).thenReturn(Optional.of(renta));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> servicio.registrar(20L, new RegistrarCobroRequest(5L, "Daño",
                        new BigDecimal("99.999"), LocalDate.of(2026, 8, 21)), auxiliar.getCorreo()));

        assertEquals("Captura el monto con máximo dos decimales.", ex.getReason());
    }

    @Test
    void registrar_fechaFuturaOAntesDeLaRenta_responde400() {
        renta.cambiarEstado(EstadoRenta.CERRADA);
        when(usuarioRepository.findByCorreoIgnoreCase(auxiliar.getCorreo())).thenReturn(Optional.of(auxiliar));
        when(rentaRepository.findById(20L)).thenReturn(Optional.of(renta));

        ResponseStatusException futura = assertThrows(ResponseStatusException.class,
                () -> servicio.registrar(20L, new RegistrarCobroRequest(5L, "Daño", new BigDecimal("100.00"),
                        LocalDate.now().plusDays(2)), auxiliar.getCorreo()));
        // La renta inicia el 1 de agosto
        ResponseStatusException antes = assertThrows(ResponseStatusException.class,
                () -> servicio.registrar(20L, new RegistrarCobroRequest(5L, "Daño", new BigDecimal("100.00"),
                        LocalDate.of(2026, 7, 31)), auxiliar.getCorreo()));

        assertEquals("La fecha del cobro no puede ser futura.", futura.getReason());
        assertEquals("La fecha del cobro no puede ser anterior al inicio de la renta.", antes.getReason());
        verify(cobroRepository, never()).save(any(Cobro.class));
    }

    @Test
    void registrar_multiplesCobrosEnMismaRenta_noSobreescribeAnteriores() {
        renta.cambiarEstado(EstadoRenta.CERRADA);
        when(usuarioRepository.findByCorreoIgnoreCase(auxiliar.getCorreo())).thenReturn(Optional.of(auxiliar));
        when(rentaRepository.findById(20L)).thenReturn(Optional.of(renta));
        when(cobroRepository.save(any(Cobro.class))).thenAnswer(inv -> inv.getArgument(0));

        servicio.registrar(20L,
                new RegistrarCobroRequest(5L, "Horquilla doblada", new BigDecimal("3500.00"), LocalDate.of(2026, 8, 21)),
                auxiliar.getCorreo());
        servicio.registrar(20L,
                new RegistrarCobroRequest(5L, "Llanta dañada", new BigDecimal("1200.00"), LocalDate.of(2026, 8, 22)),
                auxiliar.getCorreo());

        verify(cobroRepository, times(2)).save(any(Cobro.class));

        Cobro c1 = new Cobro(renta, mc030, "Horquilla doblada", new BigDecimal("3500.00"),
                LocalDate.of(2026, 8, 21), auxiliar, LocalDateTime.of(2026, 8, 21, 10, 0));
        Cobro c2 = new Cobro(renta, mc030, "Llanta dañada", new BigDecimal("1200.00"),
                LocalDate.of(2026, 8, 22), auxiliar, LocalDateTime.of(2026, 8, 22, 11, 0));
        ReflectionTestUtils.setField(c1, "id", 1L);
        ReflectionTestUtils.setField(c2, "id", 2L);
        when(cobroRepository.listarPorRenta(20L)).thenReturn(List.of(c2, c1));

        CobrosResponse lista = servicio.listarPorRenta(20L);
        assertEquals(2, lista.cobros().size());
    }

    @Test
    void registrar_enRentaProgramadaOCancelada_responde409() {
        when(usuarioRepository.findByCorreoIgnoreCase(auxiliar.getCorreo())).thenReturn(Optional.of(auxiliar));
        when(rentaRepository.findById(20L)).thenReturn(Optional.of(renta));

        renta.cambiarEstado(EstadoRenta.PROGRAMADA);
        ResponseStatusException exProgramada = assertThrows(ResponseStatusException.class,
                () -> servicio.registrar(20L, new RegistrarCobroRequest(5L, "Daño", new BigDecimal("100.00"),
                        LocalDate.of(2026, 8, 21)), auxiliar.getCorreo()));
        assertEquals(HttpStatus.CONFLICT, exProgramada.getStatusCode());

        renta.cambiarEstado(EstadoRenta.CANCELADA);
        ResponseStatusException exCancelada = assertThrows(ResponseStatusException.class,
                () -> servicio.registrar(20L, new RegistrarCobroRequest(5L, "Daño", new BigDecimal("100.00"),
                        LocalDate.of(2026, 8, 21)), auxiliar.getCorreo()));
        assertEquals(HttpStatus.CONFLICT, exCancelada.getStatusCode());

        verifyNoInteractions(cobroRepository);
    }

    @Test
    void registrar_montoInvalidoOConceptoEnBlanco_responde400() {
        renta.cambiarEstado(EstadoRenta.CERRADA);
        when(usuarioRepository.findByCorreoIgnoreCase(auxiliar.getCorreo())).thenReturn(Optional.of(auxiliar));
        when(rentaRepository.findById(20L)).thenReturn(Optional.of(renta));

        for (BigDecimal montoInvalido : new BigDecimal[] {null, BigDecimal.ZERO, new BigDecimal("0.00"),
                new BigDecimal("-50.00")}) {
            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> servicio.registrar(20L, new RegistrarCobroRequest(5L, "Daño", montoInvalido,
                            LocalDate.of(2026, 8, 21)), auxiliar.getCorreo()));
            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        }

        ResponseStatusException exConcepto = assertThrows(ResponseStatusException.class,
                () -> servicio.registrar(20L, new RegistrarCobroRequest(5L, "   ", new BigDecimal("500.00"),
                        LocalDate.of(2026, 8, 21)), auxiliar.getCorreo()));
        assertEquals(HttpStatus.BAD_REQUEST, exConcepto.getStatusCode());
        verifyNoInteractions(cobroRepository);
    }

    @Test
    void registrar_rentaNoExiste_responde404() {
        when(usuarioRepository.findByCorreoIgnoreCase(auxiliar.getCorreo())).thenReturn(Optional.of(auxiliar));
        when(rentaRepository.findById(999L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> servicio.registrar(999L, new RegistrarCobroRequest(5L, "Daño", new BigDecimal("500.00"),
                        LocalDate.of(2026, 8, 21)), auxiliar.getCorreo()));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void registrar_equipoAJenoOCancelado_responde400() {
        renta.cambiarEstado(EstadoRenta.CERRADA);
        when(usuarioRepository.findByCorreoIgnoreCase(auxiliar.getCorreo())).thenReturn(Optional.of(auxiliar));
        when(rentaRepository.findById(20L)).thenReturn(Optional.of(renta));

        ResponseStatusException exAjeno = assertThrows(ResponseStatusException.class,
                () -> servicio.registrar(20L, new RegistrarCobroRequest(99L, "Daño", new BigDecimal("500.00"),
                        LocalDate.of(2026, 8, 21)), auxiliar.getCorreo()));
        assertEquals(HttpStatus.BAD_REQUEST, exAjeno.getStatusCode());

        ResponseStatusException exCancelado = assertThrows(ResponseStatusException.class,
                () -> servicio.registrar(20L, new RegistrarCobroRequest(6L, "Daño", new BigDecimal("500.00"),
                        LocalDate.of(2026, 8, 21)), auxiliar.getCorreo()));
        assertEquals(HttpStatus.BAD_REQUEST, exCancelado.getStatusCode());
        verifyNoInteractions(cobroRepository);
    }

    @Test
    void registrar_usuarioInactivoONoEncontrado_responde403() {
        when(usuarioRepository.findByCorreoIgnoreCase("nadie@montacargasobregon.mx")).thenReturn(Optional.empty());
        ResponseStatusException exNoEncontrado = assertThrows(ResponseStatusException.class,
                () -> servicio.registrar(20L, new RegistrarCobroRequest(5L, "Daño", new BigDecimal("500.00"),
                        LocalDate.of(2026, 8, 21)), "nadie@montacargasobregon.mx"));
        assertEquals(HttpStatus.FORBIDDEN, exNoEncontrado.getStatusCode());

        auxiliar.desactivar();
        when(usuarioRepository.findByCorreoIgnoreCase(auxiliar.getCorreo())).thenReturn(Optional.of(auxiliar));
        ResponseStatusException exInactivo = assertThrows(ResponseStatusException.class,
                () -> servicio.registrar(20L, new RegistrarCobroRequest(5L, "Daño", new BigDecimal("500.00"),
                        LocalDate.of(2026, 8, 21)), auxiliar.getCorreo()));
        assertEquals(HttpStatus.FORBIDDEN, exInactivo.getStatusCode());

        verifyNoInteractions(rentaRepository, cobroRepository);
    }
}