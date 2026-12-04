package mx.montacargasobregon.backend.clientes.dto;

import java.util.ArrayList;
import java.util.List;

import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.cotizaciones.modelo.SolicitudCotizacion;

/** Un cliente registrado que se parece a quien mandó la solicitud, y por qué. */
public record ClienteCandidatoResponse(
        ClienteResponse cliente,
        List<String> coincidencias) {

    public static ClienteCandidatoResponse de(Cliente c, SolicitudCotizacion s) {
        List<String> coincidencias = new ArrayList<>();
        if (c.getCorreo().equalsIgnoreCase(s.getCorreo())) {
            coincidencias.add("correo");
        }
        if (c.getTelefono().equals(s.getTelefono())) {
            coincidencias.add("teléfono");
        }
        if (c.getEmpresa() != null && c.getEmpresa().equalsIgnoreCase(s.getEmpresa())) {
            coincidencias.add("empresa");
        }
        return new ClienteCandidatoResponse(ClienteResponse.toClienteResponse(c), coincidencias);
    }
}