package mx.montacargasobregon.backend.cotizaciones.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import mx.montacargasobregon.backend.clientes.dto.ClienteCandidatoResponse;
import mx.montacargasobregon.backend.clientes.dto.ClienteResponse;
import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.comun.DatosDireccion;
import mx.montacargasobregon.backend.cotizaciones.modelo.SolicitudCotizacion;

/** Por qué se sugiere un cliente para una solicitud. */
class ClienteCandidatoResponseTest {

    private static final SolicitudCotizacion SOLICITUD = new SolicitudCotizacion("SOL-0003",
            "Laura", "Méndez", "Ríos",
            "Refaccionaria del Norte S.A. de C.V.", "6871458820", "compras@refaccionaria.mx",
            new DatosDireccion("Morelos", "245", "Centro", "Guasave", "Sinaloa", "81000"),
            LocalDateTime.of(2026, 12, 10, 9, 0), LocalDateTime.of(2026, 12, 12, 17, 0));

    @Test
    void coincidePorCorreoSinImportarMayusculas() {
        Cliente c = cliente("otra empresa", "6870000000", "COMPRAS@Refaccionaria.mx");

        assertEquals(List.of("correo"), ClienteCandidatoResponse.de(c, SOLICITUD).coincidencias());
    }

    @Test
    void coincidePorTelefono() {
        Cliente c = cliente("otra empresa", "6871458820", "otro@correo.mx");

        assertEquals(List.of("teléfono"), ClienteCandidatoResponse.de(c, SOLICITUD).coincidencias());
    }

    @Test
    void coincidePorEmpresaSinImportarMayusculas() {
        Cliente c = cliente("REFACCIONARIA DEL NORTE S.A. DE C.V.", "6870000000", "otro@correo.mx");

        assertEquals(List.of("empresa"), ClienteCandidatoResponse.de(c, SOLICITUD).coincidencias());
    }

    @Test
    void puedeCoincidirPorVariosDatos() {
        Cliente c = cliente("Refaccionaria del Norte S.A. de C.V.", "6871458820", "compras@refaccionaria.mx");

        assertEquals(List.of("correo", "teléfono", "empresa"),
                ClienteCandidatoResponse.de(c, SOLICITUD).coincidencias());
    }

    @Test
    void unClienteSinEmpresaNoRompeLaComparacion() {
        Cliente c = cliente(null, "6871458820", "otro@correo.mx");

        assertEquals(List.of("teléfono"), ClienteCandidatoResponse.de(c, SOLICITUD).coincidencias());
    }

    @Test
    void ningunDatoIgualNoTraeCoincidencias() {
        Cliente c = cliente("otra empresa", "6870000000", "otro@correo.mx");

        assertTrue(ClienteCandidatoResponse.de(c, SOLICITUD).coincidencias().isEmpty());
    }

    @Test
    void devuelveElMismoClienteQueElRestoDelSistema() {
        Cliente c = cliente("Refaccionaria del Norte S.A. de C.V.", "6871458820", "compras@refaccionaria.mx");

        ClienteResponse cliente = ClienteCandidatoResponse.de(c, SOLICITUD).cliente();

        assertEquals("Laura", cliente.nombre());
        assertEquals("compras@refaccionaria.mx", cliente.correo());
    }

    private static Cliente cliente(String empresa, String telefono, String correo) {
        return new Cliente("Laura", "Méndez", "Ríos", empresa, telefono, correo, LocalDate.of(2026, 10, 1));
    }
}