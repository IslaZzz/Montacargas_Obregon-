package mx.montacargasobregon.backend.contratos.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.contratos.modelo.Contrato;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.rentas.modelo.Renta;

/**
 * Una fila de la lista «Contratos y rentas» (HU-34): folio, cliente, entrega, monto, estado
 * y el estado de su renta (null mientras no tiene).
 */
public record ContratoResumenResponse(
        Long id,
        String folio,
        String cliente,
        String empresa,
        LocalDateTime fechaEntrega,
        BigDecimal total, // Total con IVA
        String estado,
        String rentaEstado) {

    public static ContratoResumenResponse toContratoResumenResponse(Contrato k, Renta renta) {
        Cotizacion c = k.getCotizacion();
        Cliente cliente = c.getCliente();
        return new ContratoResumenResponse(
                k.getId(),
                k.getFolio(),
                nombreCompleto(cliente),
                cliente.getEmpresa(),
                c.getFechaHoraEntrega(),
                k.total(),
                k.getEstado().name(),
                renta == null ? null : renta.getEstado().name());
    }

    private static String nombreCompleto(Cliente c) {
        String nombre = c.getNombre() + " " + c.getApellidoPaterno();
        return c.getApellidoMaterno() == null ? nombre : nombre + " " + c.getApellidoMaterno();
    }
}