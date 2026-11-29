package mx.montacargasobregon.backend.contratos.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import mx.montacargasobregon.backend.contratos.modelo.Pago;

/** Un renglón del bloque «Pagos» del contrato (HU-24). */
public record PagoResponse(Long id, LocalDate fecha, BigDecimal monto, String tipo, String nota) {

    public static PagoResponse toPagoResponse(Pago p) {
        return new PagoResponse(p.getId(), p.getFecha(), p.getMonto(), p.getTipo().name(), p.getNota());
    }
}
