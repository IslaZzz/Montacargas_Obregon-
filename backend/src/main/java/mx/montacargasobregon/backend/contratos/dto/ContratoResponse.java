package mx.montacargasobregon.backend.contratos.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import mx.montacargasobregon.backend.contratos.modelo.Contrato;
import mx.montacargasobregon.backend.cotizaciones.dto.CotizacionResponse;
import mx.montacargasobregon.backend.cotizaciones.dto.RentaDeCotizacionResponse;
import mx.montacargasobregon.backend.rentas.modelo.Renta;

/**
 * Detalle del contrato (HU-23). Cliente, razón social, equipos, fechas, lugar y precio vienen en la cotización
 * aceptada de la que salió. Los pagos y lo que falta por pagar, de HU-24.
 */
public record ContratoResponse(
        Long id,
        String folio,
        String estado,
        LocalDateTime fechaGeneracion,
        LocalDate fechaLimiteAnticipo, // Último día para pagar; si no se paga, vence al terminar ese día
        BigDecimal anticipo, // 30 % del total con IVA
        BigDecimal total, // Total con IVA
        BigDecimal pagado,
        BigDecimal pendiente,
        List<PagoResponse> pagos,
        RentaDeCotizacionResponse renta, // La que nació al cubrir el anticipo; null mientras no se cubre
        CotizacionResponse cotizacion) {

    public static ContratoResponse toContratoResponse(Contrato k, Renta renta) {
        return new ContratoResponse(
                k.getId(),
                k.getFolio(),
                k.getEstado().name(),
                k.getFechaHoraGeneracion(),
                k.getFechaLimiteAnticipo(),
                k.getAnticipo(),
                k.total(),
                k.pagado(),
                k.pendiente(),
                k.getPagos().stream().map(PagoResponse::toPagoResponse).toList(),
                renta == null ? null : RentaDeCotizacionResponse.toRentaDeCotizacionResponse(renta),
                CotizacionResponse.toCotizacionResponse(k.getCotizacion()));
    }
}
