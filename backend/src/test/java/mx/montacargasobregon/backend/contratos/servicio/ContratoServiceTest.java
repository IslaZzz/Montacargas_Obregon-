package mx.montacargasobregon.backend.contratos.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.contratos.ContratoDePrueba;
import mx.montacargasobregon.backend.contratos.modelo.Contrato;
import mx.montacargasobregon.backend.contratos.modelo.EstadoContrato;
import mx.montacargasobregon.backend.contratos.repositorio.ContratoRepository;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.cotizaciones.modelo.EstadoCotizacion;
import mx.montacargasobregon.backend.equipos.servicio.DisponibilidadService;
import mx.montacargasobregon.backend.rentas.servicio.RentaDeCotizacionService;

/**
 * HU-23: generar el contrato, vencer el apartado y avisar en otras cotizaciones.
 * SCRUM-113: bloquear en otras cotizaciones los equipos que ya apartó un contrato con anticipo.
 */
@ExtendWith(MockitoExtension.class)
class ContratoServiceTest {

    // COT-0158 lleva MC-07 (id 7) y PT-05 (id 5) del 12 al 16 de octubre
    private static final List<Long> SUS_EQUIPOS = List.of(7L, 5L);
    private static final LocalDate ENTREGA = LocalDate.of(2026, 10, 12);
    private static final LocalDate RECOLECCION = LocalDate.of(2026, 10, 16);

    @Mock
    private ContratoRepository repositorio;

    @Mock
    private RentaDeCotizacionService rentas;

    @Mock
    private DisponibilidadService disponibilidad;

    private ContratoService servicio;
    private Cotizacion cotizacion;

    @BeforeEach
    void setUp() {
        servicio = new ContratoService(repositorio, rentas, disponibilidad);
        cotizacion = ContratoDePrueba.cotizacion();
    }

    @Test
    void elPrimerContratoEsCON0001() {
        when(repositorio.findByCotizacionId(158L)).thenReturn(Optional.empty());
        when(repositorio.ultimoNumeroFolio()).thenReturn(null);
        when(repositorio.save(any(Contrato.class))).thenAnswer(i -> i.getArgument(0));

        Contrato contrato = servicio.generar(cotizacion);

        assertEquals("CON-0001", contrato.getFolio());
        assertEquals(EstadoContrato.APARTADO, contrato.getEstado());
        assertSame(cotizacion, contrato.getCotizacion());
    }

    @Test
    void sigueLaSerieDeFolios() {
        when(repositorio.findByCotizacionId(158L)).thenReturn(Optional.empty());
        when(repositorio.ultimoNumeroFolio()).thenReturn(87);
        when(repositorio.save(any(Contrato.class))).thenAnswer(i -> i.getArgument(0));

        assertEquals("CON-0088", servicio.generar(cotizacion).getFolio());
    }

    @Test
    void unaCotizacionGeneraUnSoloContrato() {
        Contrato existente = new Contrato("CON-0087", cotizacion, LocalDateTime.of(2026, 10, 9, 11, 30));
        when(repositorio.findByCotizacionId(158L)).thenReturn(Optional.of(existente));

        assertSame(existente, servicio.generar(cotizacion));
        verify(repositorio, never()).save(any());
    }

    // Con la fecha de hoy en Sonora: el que tuvo su fecha límite ayer vence; el de hoy todavía se puede pagar
    @Test
    void venceAlTerminarElDiaDeLaFechaLimite() {
        LocalDateTime ahora = LocalDateTime.now(Cotizacion.ZONA_HORARIA);
        Contrato limiteAyer = new Contrato("CON-0086", cotizacion, ahora.minusDays(4));
        Contrato limiteHoy = new Contrato("CON-0087", cotizacion, ahora.minusDays(3));
        when(repositorio.findByEstado(EstadoContrato.APARTADO)).thenReturn(List.of(limiteAyer, limiteHoy));

        assertEquals(1, servicio.vencerApartados());
        assertEquals(EstadoContrato.APARTADO_VENCIDO, limiteAyer.getEstado());
        assertEquals(EstadoContrato.APARTADO, limiteHoy.getEstado());
    }

    // Busca por días completos: del 12 de octubre a las 00:00 al 17 a las 00:00
    @Test
    void avisaDeLosEquiposApartadosEnLasMismasFechas() {
        cotizacion.cambiarEstado(EstadoCotizacion.ENVIADA, LocalDateTime.of(2026, 10, 5, 10, 0));
        when(repositorio.equiposEnContratoDeOtraCotizacion(EstadoContrato.APARTADO, 158L, List.of(7L, 5L),
                LocalDateTime.of(2026, 10, 12, 0, 0), LocalDateTime.of(2026, 10, 17, 0, 0)))
                .thenReturn(List.of(7L));

        assertEquals(Set.of(7L), servicio.equiposEnOtraCotizacionAceptada(cotizacion));
    }

    @Test
    void unaCotizacionYaRespondidaNoAvisa() {
        cotizacion.cambiarEstado(EstadoCotizacion.ACEPTADA, LocalDateTime.of(2026, 10, 9, 11, 30));

        assertTrue(servicio.equiposEnOtraCotizacionAceptada(cotizacion).isEmpty());
        verifyNoInteractions(repositorio);
    }

    // Otro contrato pagó su anticipo: su renta tiene MC-07 en esas fechas. PT-05 no se repite y no se bloquea
    @Test
    void bloqueaLosEquiposQueYaApartoOtroContrato() {
        cotizacion.cambiarEstado(EstadoCotizacion.ENVIADA, LocalDateTime.of(2026, 10, 5, 10, 0));
        when(disponibilidad.enRenta(SUS_EQUIPOS, ENTREGA, RECOLECCION)).thenReturn(Set.of(7L));

        assertEquals(Set.of(7L), servicio.equiposBloqueados(cotizacion));
    }

    // Aceptada pero sin anticipo: si otro contrato paga primero, se queda sin esos equipos
    @Test
    void unContratoEnApartadoTambienSeBloquea() {
        cotizacion.cambiarEstado(EstadoCotizacion.ACEPTADA, LocalDateTime.of(2026, 10, 9, 11, 30));
        Contrato apartado = new Contrato("CON-0087", cotizacion, LocalDateTime.of(2026, 10, 9, 11, 30));
        when(repositorio.findByCotizacionId(158L)).thenReturn(Optional.of(apartado));
        when(disponibilidad.enRenta(SUS_EQUIPOS, ENTREGA, RECOLECCION)).thenReturn(Set.of(5L));

        assertEquals(Set.of(5L), servicio.equiposBloqueados(cotizacion));
    }

    // Con el anticipo pagado, la renta que tiene esos equipos es la suya
    @Test
    void unContratoContratadoNoSeBloqueaConSuPropiaRenta() {
        cotizacion.cambiarEstado(EstadoCotizacion.ACEPTADA, LocalDateTime.of(2026, 10, 9, 11, 30));
        Contrato contratado = new Contrato("CON-0087", cotizacion, LocalDateTime.of(2026, 10, 9, 11, 30));
        contratado.contratar();
        when(repositorio.findByCotizacionId(158L)).thenReturn(Optional.of(contratado));

        assertTrue(servicio.equiposBloqueados(cotizacion).isEmpty());
        verifyNoInteractions(disponibilidad);
    }

    @Test
    void conEquiposBloqueadosRespondeConflictoYDiceCuales() {
        when(disponibilidad.enRenta(SUS_EQUIPOS, ENTREGA, RECOLECCION)).thenReturn(Set.of(7L));

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.revisarEquiposLibres(cotizacion, "Este contrato ya no se puede pagar."));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals("Otro contrato ya apartó en esas fechas: MC-07. Este contrato ya no se puede pagar.",
                error.getReason());
    }
}
