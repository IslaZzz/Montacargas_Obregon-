package mx.montacargasobregon.backend.cotizaciones.dto;

import jakarta.validation.constraints.NotNull;
import mx.montacargasobregon.backend.cotizaciones.modelo.MotivoDescarte;

public record DescartarSolicitudRequest(
        @NotNull(message = "Elige el motivo") MotivoDescarte motivo) {
}
