package mx.montacargasobregon.backend.contratos.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.avisos.servicio.AvisoOperacionService;
import mx.montacargasobregon.backend.contratos.ContratoDePrueba;
import mx.montacargasobregon.backend.contratos.modelo.Contrato;
import mx.montacargasobregon.backend.contratos.modelo.EstadoContrato;
import mx.montacargasobregon.backend.operacion.servicio.AvanceRentaService;
import mx.montacargasobregon.backend.rentas.modelo.EstadoRenta;
import mx.montacargasobregon.backend.rentas.modelo.FaseEquipoRenta;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.revisiones.modelo.EstadoRevision;
import mx.montacargasobregon.backend.revisiones.modelo.Revision;
import mx.montacargasobregon.backend.revisiones.modelo.TipoRevision;
import mx.montacargasobregon.backend.revisiones.repositorio.RevisionRepository;
import mx.montacargasobregon.backend.traslados.modelo.EstadoTraslado;
import mx.montacargasobregon.backend.traslados.modelo.TipoTraslado;
import mx.montacargasobregon.backend.traslados.modelo.Traslado;
import mx.montacargasobregon.backend.traslados.repositorio.TrasladoRepository;

/** HU-26: cancelar un contrato y, si ya tiene, su renta. */
@ExtendWith(MockitoExtension.class)
class CancelacionContratoServiceTest {

    @Mock
    private ContratoService contratos;
    @Mock
    private TrasladoRepository traslados;
    @Mock
    private RevisionRepository revisiones;
    @Mock
    private AvisoOperacionService avisos;

    private CancelacionContratoService servicio;
    private Contrato contrato;

    @BeforeEach
    void preparar() {
        servicio = new CancelacionContratoService(contratos, traslados,
                new AvanceRentaService(traslados, revisiones), avisos);
        contrato = new Contrato("CON-0087", ContratoDePrueba.cotizacion(), LocalDateTime.of(2026, 10, 9, 11, 30));
        lenient().when(contratos.obtener(87L)).thenReturn(contrato);
    }

    @Test
    void apartadoSinRentaQuedaCanceladoYNoAvisaAOperativo() {
        when(contratos.renta(contrato)).thenReturn(Optional.empty());

        Contrato cancelado = servicio.cancelar(87L, "  El cliente pospuso la obra  ");

        assertEquals(EstadoContrato.CANCELADO, cancelado.getEstado());
        assertEquals("El cliente pospuso la obra", cancelado.getMotivoCancelacion());
        verifyNoInteractions(avisos);
    }

    @Test
    void unContratadoConRentaProgramadaSePuedeCancelar() {
        contrato.contratar(); // El anticipo ya se pagó (HU-24)
        Renta renta = renta();

        servicio.cancelar(87L, "Se arrepintió");

        assertEquals(EstadoContrato.CANCELADO, contrato.getEstado());
        assertEquals(EstadoRenta.CANCELADA, renta.getEstado());
        verify(avisos).rentaCancelada(renta, List.of());
    }

    @Test
    void conRentaProgramadaCancelaRentaEquiposTrasladosYRevisiones() {
        Renta renta = renta();
        Traslado entrega = new Traslado("TR-0001", renta, TipoTraslado.ENTREGA,
                LocalDateTime.of(2026, 10, 12, 9, 0), LocalDateTime.of(2026, 10, 12, 11, 0));
        Revision salida = new Revision(renta.getEquipos().get(0), TipoRevision.SALIDA, renta.getEntregaDesde());
        when(traslados.findByRenta(renta)).thenReturn(List.of(entrega));
        when(revisiones.findByEquipoRentaRenta(renta)).thenReturn(List.of(salida));

        Contrato cancelado = servicio.cancelar(87L, "Ya no se va a hacer la obra");

        assertEquals(EstadoContrato.CANCELADO, cancelado.getEstado());
        assertEquals(EstadoRenta.CANCELADA, renta.getEstado());
        renta.getEquipos().forEach(er -> assertEquals(FaseEquipoRenta.CANCELADO, er.getFase()));
        assertEquals(EstadoTraslado.CANCELADO, entrega.getEstado());
        assertEquals(EstadoRevision.CANCELADA, salida.getEstado());
        verify(avisos).rentaCancelada(renta, List.of(entrega));
    }

    @Test
    void sinMotivoNoSeCancela() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> servicio.cancelar(87L, "  "));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatusCode());
        assertEquals(EstadoContrato.APARTADO, contrato.getEstado());
    }

    @Test
    void unApartadoVencidoNoSeCancela() {
        contrato.vencerApartado();
        when(contratos.renta(contrato)).thenReturn(Optional.empty());

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> servicio.cancelar(87L, "Se arrepintió"));

        assertEquals(HttpStatus.CONFLICT, e.getStatusCode());
        assertEquals(EstadoContrato.APARTADO_VENCIDO, contrato.getEstado());
    }

    @Test
    void conLaRentaEnCursoNoSeCancela() {
        Renta renta = renta();
        renta.cambiarEstado(EstadoRenta.EN_CURSO);

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> servicio.cancelar(87L, "Se arrepintió"));

        assertEquals(HttpStatus.CONFLICT, e.getStatusCode());
        assertEquals(EstadoContrato.APARTADO, contrato.getEstado());
        verify(avisos, never()).rentaCancelada(any(), any());
    }

    @Test
    void conLaEntregaEnCaminoNoSeCancela() {
        Renta renta = renta();
        Traslado entrega = new Traslado("TR-0001", renta, TipoTraslado.ENTREGA,
                LocalDateTime.of(2026, 10, 12, 9, 0), LocalDateTime.of(2026, 10, 12, 11, 0));
        entrega.iniciar();
        when(traslados.findByRenta(renta)).thenReturn(List.of(entrega));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> servicio.cancelar(87L, "Se arrepintió"));

        assertEquals(HttpStatus.CONFLICT, e.getStatusCode());
        assertEquals(EstadoRenta.PROGRAMADA, renta.getEstado());
        assertEquals(EstadoContrato.APARTADO, contrato.getEstado());
    }

    // La renta de la cotización del contrato, Programada
    private Renta renta() {
        Renta renta = new Renta("R-0001", contrato.getCotizacion());
        when(contratos.renta(contrato)).thenReturn(Optional.of(renta));
        return renta;
    }
}
