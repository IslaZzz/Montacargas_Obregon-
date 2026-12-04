package mx.montacargasobregon.backend.cobros.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Datos capturados para registrar un cobro por daño o reparación en una renta (HU17). */
public record RegistrarCobroRequest(
        @NotNull(message = "El equipo dañado es obligatorio")
        Long equipoId,

        @NotBlank(message = "El concepto es obligatorio")
        @Size(max = 250, message = "El concepto no puede exceder 250 caracteres")
        String concepto,

        @NotNull(message = "El monto es obligatorio")
        @DecimalMin(value = "0.01", message = "El monto debe ser mayor a cero")
        @Digits(integer = 10, fraction = 2, message = "Captura el monto con máximo dos decimales")
        BigDecimal monto,

        @NotNull(message = "La fecha del cobro es obligatoria")
        LocalDate fecha) {
}