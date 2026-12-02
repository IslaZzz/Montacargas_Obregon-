package mx.montacargasobregon.backend.contratos.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.contratos.ContratoDePrueba;
import mx.montacargasobregon.backend.contratos.dto.RegistrarPagoRequest;
import mx.montacargasobregon.backend.contratos.modelo.Contrato;
import mx.montacargasobregon.backend.contratos.modelo.EstadoContrato;
import mx.montacargasobregon.backend.contratos.modelo.TipoPago;
import mx.montacargasobregon.backend.contratos.repositorio.ContratoRepository;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.equipos.servicio.DisponibilidadService;
import mx.montacargasobregon.backend.rentas.servicio.RentaDeCotizacionService;

/**
 * HU-24: registrar los pagos del contrato. El de prueba es CON-0087: total con IVA $9,448.20 y
 * anticipo del 30 % de $2,834.46. Se genera hoy, así que su apartado sigue vigente.
 */
@ExtendWith(MockitoExtension.class)
class RegistrarPagoTest {

    private static final LocalDate HOY = LocalDate.now(Cotizacion.ZONA_HORARIA);

    @Mock
    private ContratoRepository repositorio;

    @Mock
    private RentaDeCotizacionService rentas;

    @Mock
    private DisponibilidadService disponibilidad;

    private ContratoService servicio;
    private Contrato contrato;

    @BeforeEach
    void setUp() {
        servicio = new ContratoService(repositorio, rentas, disponibilidad);
        contrato = new Contrato("CON-0087", ContratoDePrueba.cotizacion(), LocalDateTime.now(Cotizacion.ZONA_HORARIA));
    }

    @Test
    void unPagoValidoSeGuardaYRecalculaLoPendiente() {
        when(repositorio.findById(87L)).thenReturn(Optional.of(contrato));

        servicio.registrarPago(87L, pago("1000.00", TipoPago.ANTICIPO, "  Transferencia  "));

        assertEquals(1, contrato.getPagos().size());
        assertEquals("Transferencia", contrato.getPagos().get(0).getNota());
        assertEquals(new BigDecimal("1000.00"), contrato.pagado());
        assertEquals(new BigDecimal("8448.20"), contrato.pendiente());
        // No cubre el anticipo: sigue Apartado y todavía no hay renta
        assertEquals(EstadoContrato.APARTADO, contrato.getEstado());
        verify(rentas, never()).crear(contrato.getCotizacion());
    }

    @Test
    void unMontoDeCeroNoSeGuarda() {
        when(repositorio.findById(87L)).thenReturn(Optional.of(contrato));

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.registrarPago(87L, pago("0", TipoPago.ANTICIPO, null)));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertTrue(contrato.getPagos().isEmpty());
    }

    @Test
    void unMontoNegativoNoSeGuarda() {
        when(repositorio.findById(87L)).thenReturn(Optional.of(contrato));

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.registrarPago(87L, pago("-500.00", TipoPago.ANTICIPO, null)));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertTrue(contrato.getPagos().isEmpty());
    }

    @Test
    void unMontoMayorALoPendienteNoSeGuarda() {
        when(repositorio.findById(87L)).thenReturn(Optional.of(contrato));

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.registrarPago(87L, pago("9448.21", TipoPago.ANTICIPO, null)));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals("El monto supera lo pendiente", error.getReason());
        assertTrue(contrato.getPagos().isEmpty());
    }

    @Test
    void sePuedePagarExactamenteLoPendiente() {
        when(repositorio.findById(87L)).thenReturn(Optional.of(contrato));

        servicio.registrarPago(87L, pago("9448.20", TipoPago.ANTICIPO, null));

        assertEquals(0, contrato.pendiente().signum());
        assertEquals(EstadoContrato.CONTRATADO, contrato.getEstado());
    }

    // 10 % y luego 20 %: al llegar al 30 % pasa a Contratado y nace la renta una sola vez
    @Test
    void elPagoQueCompletaElAnticipoContrataYCreaLaRentaUnaVez() {
        when(repositorio.findById(87L)).thenReturn(Optional.of(contrato));

        servicio.registrarPago(87L, pago("944.82", TipoPago.ANTICIPO, null));
        assertEquals(EstadoContrato.APARTADO, contrato.getEstado());
        verify(rentas, never()).crear(contrato.getCotizacion());

        servicio.registrarPago(87L, pago("1889.64", TipoPago.ANTICIPO, null));
        assertEquals(EstadoContrato.CONTRATADO, contrato.getEstado());
        verify(rentas, times(1)).crear(contrato.getCotizacion());

        // Un pago del resto ya no vuelve a crear la renta
        servicio.registrarPago(87L, pago("3000.00", TipoPago.PAGO, null));
        assertEquals(EstadoContrato.CONTRATADO, contrato.getEstado());
        verify(rentas, times(1)).crear(contrato.getCotizacion());
        assertEquals(new BigDecimal("3613.74"), contrato.pendiente());
    }

    @Test
    void unContratoVencidoNoAceptaPagos() {
        contrato.vencerApartado();
        when(repositorio.findById(87L)).thenReturn(Optional.of(contrato));

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.registrarPago(87L, pago("2834.46", TipoPago.ANTICIPO, null)));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertTrue(contrato.getPagos().isEmpty());
        verify(rentas, never()).crear(contrato.getCotizacion());
    }

    // Ya pasó la fecha límite pero la tarea de cada minuto todavía no lo marcó como vencido
    @Test
    void unApartadoConElPlazoTerminadoNoAceptaPagos() {
        Contrato atrasado = new Contrato("CON-0086", ContratoDePrueba.cotizacion(),
                LocalDateTime.now(Cotizacion.ZONA_HORARIA).minusDays(Contrato.DIAS_PARA_ANTICIPO + 1));
        when(repositorio.findById(86L)).thenReturn(Optional.of(atrasado));

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.registrarPago(86L, pago("2834.46", TipoPago.ANTICIPO, null)));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(EstadoContrato.APARTADO, atrasado.getEstado());
        assertTrue(atrasado.getPagos().isEmpty());
    }

    // SCRUM-113: otro contrato pagó primero su anticipo y su renta ya tiene MC-07 del 12 al 16 de octubre
    @Test
    void unApartadoConEquiposQueYaApartoOtroContratoNoSePaga() {
        when(repositorio.findById(87L)).thenReturn(Optional.of(contrato));
        when(disponibilidad.enRenta(List.of(7L, 5L), LocalDate.of(2026, 10, 12), LocalDate.of(2026, 10, 16)))
                .thenReturn(Set.of(7L));

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.registrarPago(87L, pago("2834.46", TipoPago.ANTICIPO, null)));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals("Otro contrato ya apartó en esas fechas: MC-07. Este contrato ya no se puede pagar.",
                error.getReason());
        assertTrue(contrato.getPagos().isEmpty());
        assertEquals(EstadoContrato.APARTADO, contrato.getEstado());
        verify(rentas, never()).crear(contrato.getCotizacion());
    }

    // SCRUM-113: si otro contrato con MC-07 o PT-05 está pagando, espera su turno y luego revisa
    @Test
    void elPagoDeUnApartadoTomaSusEquiposAntesDeRevisarlos() {
        when(repositorio.findById(87L)).thenReturn(Optional.of(contrato));

        servicio.registrarPago(87L, pago("1000.00", TipoPago.ANTICIPO, null));

        InOrder orden = inOrder(disponibilidad);
        orden.verify(disponibilidad).tomar(List.of(7L, 5L));
        orden.verify(disponibilidad).enRenta(List.of(7L, 5L), LocalDate.of(2026, 10, 12), LocalDate.of(2026, 10, 16));
    }

    // Ya contratado, sus equipos están en su propia renta: no hay que tomarlos ni revisarlos
    @Test
    void unPagoDeUnContratadoNoTomaLosEquipos() {
        contrato.contratar();
        when(repositorio.findById(87L)).thenReturn(Optional.of(contrato));

        servicio.registrarPago(87L, pago("1000.00", TipoPago.PAGO, null));

        verify(disponibilidad, never()).tomar(any());
        assertEquals(1, contrato.getPagos().size());
    }

    @Test
    void unContratoQueNoExisteResponde404() {
        when(repositorio.findById(99L)).thenReturn(Optional.empty());

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.registrarPago(99L, pago("100.00", TipoPago.ANTICIPO, null)));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    private static RegistrarPagoRequest pago(String monto, TipoPago tipo, String nota) {
        return new RegistrarPagoRequest(new BigDecimal(monto), HOY, tipo, nota);
    }
}
