package mx.montacargasobregon.backend.cotizaciones.dto;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import mx.montacargasobregon.backend.comun.dto.DatosDireccionRequest;

public record CrearSolicitudRequest(
        @NotBlank(message = "Este dato es obligatorio")
        @Size(max = 50, message = "Escribe máximo 50 caracteres")
        String nombre,

        @NotBlank(message = "Este dato es obligatorio")
        @Size(max = 50, message = "Escribe máximo 50 caracteres")
        String apellidoPaterno,

        @Size(max = 50, message = "Escribe máximo 50 caracteres")
        String apellidoMaterno,

        @NotBlank(message = "Este dato es obligatorio")
        @Size(max = 150, message = "Escribe máximo 150 caracteres")
        String empresa,

        @NotBlank(message = "Este dato es obligatorio")
        @Pattern(regexp = "\\d{10}", message = "Escribe un teléfono de 10 dígitos")
        String telefono,

        @NotBlank(message = "Este dato es obligatorio")
        @Size(max = 150, message = "Escribe máximo 150 caracteres")
        @Pattern(regexp = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$",
                message = "Escribe un correo válido, por ejemplo nombre@empresa.com")
        String correo,

        @NotNull(message = "Este dato es obligatorio")
        @Valid
        DatosDireccionRequest direccionEntrega,

        @NotEmpty(message = "Incluye al menos un equipo")
        @Valid
        List<Equipo> equipos,

        @NotNull(message = "Este dato es obligatorio")
        LocalDateTime fechaHoraEntrega,

        @NotNull(message = "Este dato es obligatorio")
        LocalDateTime fechaHoraRecoleccion) {

    /** Una línea: cuántos equipos de una categoría. */
    public record Equipo(
            @NotNull(message = "Este dato es obligatorio")
            Long categoriaId,

            @NotNull(message = "Este dato es obligatorio")
            @Min(value = 1, message = "La cantidad debe ser al menos 1")
            Integer cantidad) {
    }
}