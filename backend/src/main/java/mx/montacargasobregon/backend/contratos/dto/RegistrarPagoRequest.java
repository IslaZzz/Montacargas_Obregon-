package mx.montacargasobregon.backend.contratos.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import mx.montacargasobregon.backend.contratos.modelo.TipoPago;

/** Lo que pide el diálogo «Registrar pago» (HU-24). */
public record RegistrarPagoRequest(
        @NotNull(message = "Escribe el monto")
        @Positive(message = "El monto debe ser mayor a cero")
        @Digits(integer = 10, fraction = 2, message = "El monto lleva hasta dos decimales")
        BigDecimal monto,
        @NotNull(message = "Elige la fecha") LocalDate fecha,
        @NotNull(message = "Elige el tipo") TipoPago tipo,
        @Size(max = 200, message = "La nota lleva hasta 200 caracteres") String nota) {
}
