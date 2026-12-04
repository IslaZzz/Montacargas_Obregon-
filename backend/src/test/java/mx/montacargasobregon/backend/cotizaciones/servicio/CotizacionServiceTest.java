package mx.montacargasobregon.backend.cotizaciones.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.comun.DatosContactoSitio;
import mx.montacargasobregon.backend.comun.DatosDireccion;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.cotizaciones.modelo.EquipoCotizacion;
import mx.montacargasobregon.backend.cotizaciones.modelo.EstadoCotizacion;
import mx.montacargasobregon.backend.cotizaciones.repositorio.CotizacionRepository;
import mx.montacargasobregon.backend.equipos.modelo.Equipo;
import mx.montacargasobregon.backend.contratos.servicio.ContratoService;
import mx.montacargasobregon.backend.rentas.servicio.RentaDeCotizacionService;
import mx.montacargasobregon.backend.usuarios.repositorio.UsuarioRepository;

/** Cambios de estado de la cotización y el contrato que se genera al aceptarla (HU-20 y HU-23). */
@ExtendWith(MockitoExtension.class)
class CotizacionServiceTest {

    @Mock
    private CotizacionRepository repositorio;

    @Mock
    private RentaDeCotizacionService rentas;

    @Mock
    private ContratoService contratos;

    @Mock
    private UsuarioRepository usuarios;

    private CotizacionService servicio;
    private Cotizacion cotizacion;

    @BeforeEach
    void setUp() {
        servicio = new CotizacionService(repositorio, rentas, contratos, usuarios);

        Cliente cliente = new Cliente("Carlos", "Ramírez", "Soto", "Persona física", "6445551234",
                "carlos.ramirez@correo.com", LocalDate.of(2026, 11, 1));
        cotizacion = new Cotizacion("COT-0003", cliente, null,
                LocalDateTime.of(2026, 11, 18, 8, 0), LocalDateTime.of(2026, 11, 20, 18, 0),
                new DatosDireccion("Calle Jalisco", "312", "Centro", "Navojoa", "Sonora", "85800"),
                new DatosContactoSitio("Carlos Ramírez", "6445551234"),
                new BigDecimal("1500.00"), new BigDecimal("240.00"), new BigDecimal("1740.00"));
        ReflectionTestUtils.setField(cotizacion, "id", 3L);
        cotizacion.agregarEquipo(new EquipoCotizacion(new Equipo("MC-07", "SER-0007", 2022, null),
                new BigDecimal("500.00"), new BigDecimal("1500.00")));
        when(repositorio.findById(3L)).thenReturn(Optional.of(cotizacion));
    }

    // HU-23: al aceptar ya no nace la renta, se genera el contrato. La renta nace con el anticipo (HU-24)
    @Test
    void aceptarGeneraElContratoYNoLaRenta() {
        cotizacion.cambiarEstado(EstadoCotizacion.ENVIADA, LocalDateTime.of(2026, 11, 12, 10, 0));

        servicio.cambiarEstado(3L, EstadoCotizacion.ACEPTADA);

        assertEquals(EstadoCotizacion.ACEPTADA, cotizacion.getEstado());
        verify(contratos).generar(cotizacion);
        verifyNoInteractions(rentas);
    }

    // SCRUM-113: otro contrato ya apartó uno de sus equipos; no queda aceptada ni se genera el contrato
    @Test
    void conEquiposBloqueadosNoSeAcepta() {
        cotizacion.cambiarEstado(EstadoCotizacion.ENVIADA, LocalDateTime.of(2026, 11, 12, 10, 0));
        doThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Otro contrato ya apartó en esas fechas: MC-07."))
                .when(contratos).revisarEquiposLibres(eq(cotizacion), anyString());

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.cambiarEstado(3L, EstadoCotizacion.ACEPTADA));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(EstadoCotizacion.ENVIADA, cotizacion.getEstado());
        verify(contratos, never()).generar(cotizacion);
    }

    @Test
    void noAceptadaNoGeneraContratoNiRenta() {
        cotizacion.cambiarEstado(EstadoCotizacion.ENVIADA, LocalDateTime.of(2026, 11, 12, 10, 0));

        servicio.cambiarEstado(3L, EstadoCotizacion.NO_ACEPTADA);

        assertEquals(EstadoCotizacion.NO_ACEPTADA, cotizacion.getEstado());
        verifyNoInteractions(contratos, rentas);
    }

    @Test
    void enviarNoGeneraContratoNiRenta() {
        cotizacion.definirPrecio();

        servicio.cambiarEstado(3L, EstadoCotizacion.ENVIADA);

        assertEquals(EstadoCotizacion.ENVIADA, cotizacion.getEstado());
        verifyNoInteractions(contratos, rentas);
    }

    @Test
    void marcarEnviadaPasaUnBorradorConPrecioAEnviadaConFecha() {
        cotizacion.definirPrecio();

        servicio.cambiarEstado(3L, EstadoCotizacion.ENVIADA);

        assertEquals(EstadoCotizacion.ENVIADA, cotizacion.getEstado());
        assertNotNull(cotizacion.getFechaHoraEnvio());
    }

    @Test
    void unaEnviadaConfirmadaOtraVezNoCambia() {
        cotizacion.definirPrecio();
        LocalDateTime enviada = LocalDateTime.of(2026, 11, 12, 10, 0);
        cotizacion.cambiarEstado(EstadoCotizacion.ENVIADA, enviada);

        servicio.cambiarEstado(3L, EstadoCotizacion.ENVIADA);

        assertEquals(EstadoCotizacion.ENVIADA, cotizacion.getEstado());
        assertEquals(enviada, cotizacion.getFechaHoraEnvio());
    }

    @Test
    void unBorradorSinPrecioResponde409() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.cambiarEstado(3L, EstadoCotizacion.ENVIADA));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals("Esta cotización no se puede enviar en su estado actual.", error.getReason());
        assertEquals(EstadoCotizacion.BORRADOR, cotizacion.getEstado());
        assertNull(cotizacion.getFechaHoraEnvio());
    }

    @ParameterizedTest
    @EnumSource(value = EstadoCotizacion.class, names = { "ACEPTADA", "RECHAZADA", "EN_AUTORIZACION" })
    void unEstadoQueNoSeEnviaResponde409(EstadoCotizacion estado) {
        cotizacion.definirPrecio();
        ReflectionTestUtils.setField(cotizacion, "estado", estado);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.cambiarEstado(3L, EstadoCotizacion.ENVIADA));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(estado, cotizacion.getEstado());
        assertNull(cotizacion.getFechaHoraEnvio());
    }
}
