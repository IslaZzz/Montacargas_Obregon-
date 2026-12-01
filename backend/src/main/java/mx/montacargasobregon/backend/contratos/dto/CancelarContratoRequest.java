package mx.montacargasobregon.backend.contratos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cuerpo de POST /api/contratos/5/cancelacion (HU-26). */
public record CancelarContratoRequest(
        @NotBlank(message = "Escribe el motivo de la cancelación")
        @Size(max = 500, message = "El motivo admite máximo 500 caracteres") String motivo) {
}
