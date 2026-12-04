package mx.montacargasobregon.backend.cotizaciones.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.clientes.modelo.DireccionFiscal;
import mx.montacargasobregon.backend.clientes.modelo.RazonSocial;
import mx.montacargasobregon.backend.clientes.servicio.ClienteService;
import mx.montacargasobregon.backend.comun.DatosDireccion;
import mx.montacargasobregon.backend.comun.dto.DatosDireccionRequest;
import mx.montacargasobregon.backend.cotizaciones.dto.CrearCotizacionRequest;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.cotizaciones.modelo.EstadoCotizacion;
import mx.montacargasobregon.backend.cotizaciones.repositorio.CotizacionRepository;
import mx.montacargasobregon.backend.equipos.modelo.Categoria;
import mx.montacargasobregon.backend.equipos.modelo.Equipo;
import mx.montacargasobregon.backend.equipos.modelo.EstadoEquipo;
import mx.montacargasobregon.backend.equipos.modelo.Modelo;
import mx.montacargasobregon.backend.equipos.servicio.DisponibilidadService;
import mx.montacargasobregon.backend.equipos.servicio.EquipoService;

@ExtendWith(MockitoExtension.class)
class CrearCotizacionServiceTest {

    // A partir de hoy: el servicio no acepta fechas que ya pasaron. 5 días, como en la Figma (12 al 16)
    private static final LocalDateTime ENTREGA = LocalDate.now(Cotizacion.ZONA_HORARIA).plusDays(7).atTime(9, 0);
    private static final LocalDateTime RECOLECCION = ENTREGA.toLocalDate().plusDays(4).atTime(17, 0);

    @Mock
    private CotizacionRepository repositorio;
    @Mock
    private ClienteService clienteService;
    @Mock
    private EquipoService equipoService;
    @Mock
    private DisponibilidadService disponibilidad;
    @Mock
    private SolicitudCotizacionService solicitudes;

    private CrearCotizacionService servicio;
    private Cliente cliente;

    @BeforeEach
    void preparar() {
        servicio = new CrearCotizacionService(repositorio, clienteService, equipoService, disponibilidad, solicitudes);

        cliente = new Cliente("Ramón", "Gutiérrez", "Soto", "Constructora del Valle de Guasave",
                "6871234567", "compras@cdvguasave.mx", LocalDate.of(2026, 10, 1));
        ReflectionTestUtils.setField(cliente, "id", 1L);
        RazonSocial razon = new RazonSocial("Constructora del Valle de Guasave S.A. de C.V.", "CVG150312KD4",
                new DireccionFiscal("Blvd. Central", "1250", "Centro", "Guasave", "81000"));
        ReflectionTestUtils.setField(razon, "id", 10L);
        cliente.agregarRazonSocial(razon);
    }

    @Test
    void creaBorradorConFolioYTotalesDelFigma() {
        when(clienteService.obtener(1L)).thenReturn(cliente);
        when(equipoService.obtener(7L)).thenReturn(equipo(7L, "MC-07", "1200.00"));
        when(equipoService.obtener(5L)).thenReturn(equipo(5L, "PT-05", "250.00"));
        when(repositorio.ultimoId()).thenReturn(0L);
        when(repositorio.save(any(Cotizacion.class))).thenAnswer(inv -> inv.getArgument(0));

        Cotizacion c = servicio.crear(solicitud(10L, ENTREGA, RECOLECCION, List.of(7L, 5L)));

        assertEquals("COT-0001", c.getFolio());
        assertEquals(EstadoCotizacion.BORRADOR, c.getEstado());
        assertEquals(5L, c.getDias());
        assertEquals(new BigDecimal("1200.00"), c.getEquipos().get(0).getTarifa());
        assertEquals(new BigDecimal("6000.00"), c.getEquipos().get(0).getImporte());
        assertEquals(new BigDecimal("1250.00"), c.getEquipos().get(1).getImporte());
        assertEquals(new BigDecimal("7250.00"), c.getSubtotal());
        assertEquals(new BigDecimal("1160.00"), c.getIva());
        assertEquals(new BigDecimal("8410.00"), c.getTotal());
    }

    @Test
    void guardaLaDireccionYElContactoDeLaObraSinEspaciosDeMas() {
        when(clienteService.obtener(1L)).thenReturn(cliente);
        when(equipoService.obtener(7L)).thenReturn(equipo(7L, "MC-07", "1200.00"));
        when(repositorio.ultimoId()).thenReturn(0L);
        when(repositorio.save(any(Cotizacion.class))).thenAnswer(inv -> inv.getArgument(0));
        var direccion = new DatosDireccionRequest(" Carretera Guasave–Los Mochis ", "km 4.5", "Parque Industrial",
                "Guasave", " Sinaloa ", "81100");

        Cotizacion c = servicio.crear(solicitud(10L, ENTREGA, RECOLECCION, List.of(7L), direccion, null));

        DatosDireccion obra = c.getDireccionObra();
        assertEquals("Carretera Guasave–Los Mochis", obra.getCalle());
        assertEquals("Sinaloa", obra.getEstado());
        assertEquals("81100", obra.getCodigoPostal());
        assertEquals("Ing. Raúl Soto", c.getContactoObra().getNombre());
        assertEquals("6872104455", c.getContactoObra().getTelefono());
        assertEquals(BigDecimal.ZERO, c.getTrasladoEntrega());
        assertNull(c.getDescuento());
    }

    @Test
    void elFolioSigueAlUltimoGuardado() {
        when(clienteService.obtener(1L)).thenReturn(cliente);
        when(equipoService.obtener(7L)).thenReturn(equipo(7L, "MC-07", "1200.00"));
        when(repositorio.ultimoId()).thenReturn(41L);
        when(repositorio.save(any(Cotizacion.class))).thenAnswer(inv -> inv.getArgument(0));

        Cotizacion c = servicio.crear(solicitud(10L, ENTREGA, RECOLECCION, List.of(7L)));

        assertEquals("COT-0042", c.getFolio());
    }

    @Test
    void razonSocialDeOtroClienteFalla() {
        when(clienteService.obtener(1L)).thenReturn(cliente);

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.crear(solicitud(99L, ENTREGA, RECOLECCION, List.of(7L))));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    @Test
    void recoleccionAntesDeLaEntregaFalla() {
        when(clienteService.obtener(1L)).thenReturn(cliente);

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.crear(solicitud(10L, ENTREGA, ENTREGA.minusHours(1), List.of(7L))));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    @Test
    void equipoRepetidoFalla() {
        when(clienteService.obtener(1L)).thenReturn(cliente);

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.crear(solicitud(10L, ENTREGA, RECOLECCION, List.of(7L, 7L))));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    @Test
    void equipoEnMantenimientoNoSePuedeCotizar() {
        when(clienteService.obtener(1L)).thenReturn(cliente);
        Equipo enTaller = equipo(7L, "MC-07", "1200.00");
        enTaller.cambiarEstado(EstadoEquipo.EN_MANTENIMIENTO);
        when(equipoService.obtener(7L)).thenReturn(enTaller);

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.crear(solicitud(10L, ENTREGA, RECOLECCION, List.of(7L))));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }

    @Test
    void equipoQueYaApartoOtroContratoEnEsasFechasNoSeCotiza() {
        when(clienteService.obtener(1L)).thenReturn(cliente);
        when(equipoService.obtener(7L)).thenReturn(equipo(7L, "MC-07", "1200.00"));
        when(equipoService.obtener(5L)).thenReturn(equipo(5L, "PT-05", "250.00"));
        when(disponibilidad.enRenta(List.of(7L, 5L), ENTREGA.toLocalDate(), RECOLECCION.toLocalDate()))
                .thenReturn(Set.of(7L));

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.crear(solicitud(10L, ENTREGA, RECOLECCION, List.of(7L, 5L))));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals("Otro contrato ya apartó en esas fechas: MC-07. Quita esos equipos o cambia las fechas.",
                error.getReason());
        verify(repositorio, never()).save(any(Cotizacion.class));
    }

    @Test
    void conSolicitudLaConvierteAlGuardar() {
        prepararGuardado();

        Cotizacion c = servicio.crear(solicitudDesde(5L));

        verify(solicitudes).convertir(5L, c);
    }

    @Test
    void sinSolicitudNoTocaLasSolicitudes() {
        prepararGuardado();

        servicio.crear(solicitudDesde(null));

        verifyNoInteractions(solicitudes);
    }

    @Test
    void solicitudYaConvertidaFalla() {
        prepararGuardado();
        doThrow(new ResponseStatusException(HttpStatus.CONFLICT, "La solicitud ya fue convertida o descartada"))
                .when(solicitudes).convertir(any(), any());

        var error = assertThrows(ResponseStatusException.class, () -> servicio.crear(solicitudDesde(5L)));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }

    // Lo que necesita una cotización válida para guardarse
    private void prepararGuardado() {
        when(clienteService.obtener(1L)).thenReturn(cliente);
        when(equipoService.obtener(7L)).thenReturn(equipo(7L, "MC-07", "1200.00"));
        when(repositorio.ultimoId()).thenReturn(0L);
        when(repositorio.save(any(Cotizacion.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static Equipo equipo(Long id, String numeroUnidad, String tarifaDia) {
        Modelo modelo = new Modelo("Modelo " + numeroUnidad, "Toyota", "COD-" + id, null,
                new BigDecimal(tarifaDia), new Categoria("Montacargas"));
        Equipo equipo = new Equipo(numeroUnidad, "SERIE-" + id, 2022, modelo);
        equipo.cambiarEstado(EstadoEquipo.OPERATIVO); // Ya pasó su revisión de entrada
        ReflectionTestUtils.setField(equipo, "id", id);
        return equipo;
    }

    private static CrearCotizacionRequest solicitudDesde(Long solicitudId) {
        return solicitud(10L, ENTREGA, RECOLECCION, List.of(7L), direccionObra(), solicitudId);
    }

    private static CrearCotizacionRequest solicitud(Long razonSocialId, LocalDateTime entrega,
                                                    LocalDateTime recoleccion, List<Long> equipoIds) {
        return solicitud(razonSocialId, entrega, recoleccion, equipoIds, direccionObra(), null);
    }

    private static CrearCotizacionRequest solicitud(Long razonSocialId, LocalDateTime entrega,
                                                    LocalDateTime recoleccion, List<Long> equipoIds,
                                                    DatosDireccionRequest direccionObra, Long solicitudId) {
        return new CrearCotizacionRequest(
                1L, razonSocialId, entrega, recoleccion, direccionObra,
                "Ing. Raúl Soto", "6872104455", equipoIds, solicitudId);
    }

    private static DatosDireccionRequest direccionObra() {
        return new DatosDireccionRequest("Carretera Guasave–Los Mochis", "km 4.5", "Parque Industrial", "Guasave",
                "Sinaloa", "81100");
    }
}