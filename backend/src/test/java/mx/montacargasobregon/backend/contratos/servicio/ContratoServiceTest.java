package mx.montacargasobregon.backend.contratos.servicio;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.Mock;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;

import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.contratos.ContratoDePrueba;
import mx.montacargasobregon.backend.contratos.dto.ContratoResumenResponse;
import mx.montacargasobregon.backend.contratos.modelo.Contrato;
import mx.montacargasobregon.backend.contratos.modelo.EstadoContrato;
import mx.montacargasobregon.backend.contratos.repositorio.ContratoRepository;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.cotizaciones.modelo.EstadoCotizacion;
import mx.montacargasobregon.backend.rentas.modelo.EstadoRenta;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.rentas.servicio.RentaDeCotizacionService;

/** HU-23: generar el contrato, vencer el apartado y avisar en otras cotizaciones. HU-34: lista de contratos. */
@ExtendWith(MockitoExtension.class)
class ContratoServiceTest {

    @Mock
    private ContratoRepository repositorio;

    @Mock
    private RentaDeCotizacionService rentas;

    private ContratoService servicio;
    private Cotizacion cotizacion;

    @BeforeEach
    void setUp() {
        servicio = new ContratoService(repositorio, rentas);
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

    // ===== HU-34: lista «Contratos y rentas» =====

    @Test
    void listaElContratoConElEstadoDeSuRenta() {
        Contrato contrato = new Contrato("CON-0087", cotizacion, LocalDateTime.of(2026, 10, 9, 11, 30));
        when(repositorio.findAllConCliente()).thenReturn(List.of(contrato));
        Renta renta = mock(Renta.class);
        when(renta.getEstado()).thenReturn(EstadoRenta.EN_CURSO);
        when(rentas.buscarDeCotizaciones(List.of(158L))).thenReturn(Map.of(158L, renta));

        List<ContratoResumenResponse> lista = servicio.listar();

        assertEquals(1, lista.size());
        ContratoResumenResponse fila = lista.get(0);
        Cliente cliente = cotizacion.getCliente();
        assertEquals("CON-0087", fila.folio());
        assertTrue(fila.cliente().startsWith(cliente.getNombre() + " " + cliente.getApellidoPaterno()));
        assertEquals(cliente.getEmpresa(), fila.empresa());
        assertEquals(cotizacion.getFechaHoraEntrega(), fila.fechaEntrega());
        assertEquals(contrato.total(), fila.total());
        assertEquals("APARTADO", fila.estado());
        assertEquals("EN_CURSO", fila.rentaEstado());
    }

    // Sin renta todavía: la columna «Renta» muestra «—» (HU-34, criterio 2)
    @Test
    void unContratoSinRentaNoTraeEstadoDeRenta() {
        Contrato contrato = new Contrato("CON-0087", cotizacion, LocalDateTime.of(2026, 10, 9, 11, 30));
        when(repositorio.findAllConCliente()).thenReturn(List.of(contrato));

        ContratoResumenResponse fila = servicio.listar().get(0);

        assertNull(fila.rentaEstado());
        // Las rentas se buscan en una sola consulta para todas las cotizaciones
        verify(rentas).buscarDeCotizaciones(List.of(158L));
    }

    @Test
    void sinContratosRegresaUnaListaVacia() {
        when(repositorio.findAllConCliente()).thenReturn(List.of());

        assertTrue(servicio.listar().isEmpty());
    }
}
