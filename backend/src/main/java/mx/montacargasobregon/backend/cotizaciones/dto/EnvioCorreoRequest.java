package mx.montacargasobregon.backend.cotizaciones.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Lo que se captura en «Enviar por correo» (HU-19). */
public record EnvioCorreoRequest(
        @NotBlank(message = "Captura un correo")
        @Email(message = "Escribe un correo válido")
        @Size(max = 150, message = "El correo es demasiado largo")
        String para,

        @NotBlank(message = "Captura el asunto")
        @Size(max = 150, message = "El asunto es demasiado largo")
        String asunto,

        @NotBlank(message = "Captura el mensaje")
        @Size(max = 2000, message = "El mensaje es demasiado largo")
        String mensaje
) {}