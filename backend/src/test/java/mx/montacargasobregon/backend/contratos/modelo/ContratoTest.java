package mx.montacargasobregon.backend.contratos.modelo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import mx.montacargasobregon.backend.contratos.ContratoDePrueba;

/** HU-23: el contrato nace Apartado, con anticipo del 30 % y 3 días para pagarlo. */
class ContratoTest {

    private final Contrato contrato = new Contrato("CON-0087", ContratoDePrueba.cotizacion(),
            LocalDateTime.of(2026, 10, 9, 11, 30));

    @Test
    void naceApartadoConElAnticipoDel30PorCiento() {
        assertEquals(EstadoContrato.APARTADO, contrato.getEstado());
        // $9,448.20 × 30 % = $2,834.46, como en el prototipo
        assertEquals(new BigDecimal("2834.46"), contrato.getAnticipo());
    }

    @Test
    void fechaLimiteEsLaAceptacionMasTresDias() {
        assertEquals(LocalDate.of(2026, 10, 12), contrato.getFechaLimiteAnticipo());
    }

    // Inclusivo: el 12 todavía se puede pagar; vence al terminar ese día
    @Test
    void sePuedePagarHastaElDiaDeLaFechaLimite() {
        assertFalse(contrato.plazoDeAnticipoTerminado(LocalDate.of(2026, 10, 11)));
        assertFalse(contrato.plazoDeAnticipoTerminado(LocalDate.of(2026, 10, 12)));
        assertTrue(contrato.plazoDeAnticipoTerminado(LocalDate.of(2026, 10, 13)));
    }

    @Test
    void vencerApartado() {
        contrato.vencerApartado();

        assertEquals(EstadoContrato.APARTADO_VENCIDO, contrato.getEstado());
    }

    // HU-26. La entrega de COT-0158 es el 12 de octubre
    @Test
    void conTresDiasOMasSeDevuelveElAnticipo() {
        assertEquals(5, contrato.diasDeAnticipacion(LocalDate.of(2026, 10, 7)));
        assertTrue(contrato.devuelveAnticipo(LocalDate.of(2026, 10, 7)));
        assertTrue(contrato.devuelveAnticipo(LocalDate.of(2026, 10, 9))); // Exactamente 3 días
    }

    @Test
    void conMenosDeTresDiasSePierde() {
        assertEquals(2, contrato.diasDeAnticipacion(LocalDate.of(2026, 10, 10)));
        assertFalse(contrato.devuelveAnticipo(LocalDate.of(2026, 10, 10)));
        assertEquals(0, contrato.diasDeAnticipacion(LocalDate.of(2026, 10, 15))); // Ya pasó la entrega
    }

    @Test
    void sinRentaSoloSeCancelaUnApartado() {
        assertTrue(contrato.puedeCancelarse(null));

        contrato.vencerApartado();
        assertFalse(contrato.puedeCancelarse(null));
    }

    @Test
    void cancelarGuardaElMotivoYLaFecha() {
        LocalDateTime cuando = LocalDateTime.of(2026, 10, 9, 16, 0);

        contrato.cancelar("El cliente pospuso la obra", cuando);

        assertEquals(EstadoContrato.CANCELADO, contrato.getEstado());
        assertEquals("El cliente pospuso la obra", contrato.getMotivoCancelacion());
        assertEquals(cuando, contrato.getFechaHoraCancelacion());
        assertFalse(contrato.puedeCancelarse(null));
    }
}
