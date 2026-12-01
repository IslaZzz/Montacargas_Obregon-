package mx.montacargasobregon.backend.cobros.controlador;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import mx.montacargasobregon.backend.cobros.dto.CobroResponse;
import mx.montacargasobregon.backend.cobros.dto.CobrosResponse;
import mx.montacargasobregon.backend.cobros.dto.RegistrarCobroRequest;
import mx.montacargasobregon.backend.cobros.servicio.CobroService;

/** Cobros por daños o reparaciones en rentas (HU17). */
@RestController
@RequestMapping("/api/rentas/{rentaId}/cobros")
public class CobroController {

    private final CobroService servicio;

    public CobroController(CobroService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public CobrosResponse listar(@PathVariable Long rentaId) {
        return servicio.listarPorRenta(rentaId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CobroResponse registrar(@PathVariable Long rentaId,
                                   @Valid @RequestBody RegistrarCobroRequest request,
                                   Authentication usuario) {
        String correo = usuario == null ? null : usuario.getName();
        return servicio.registrar(rentaId, request, correo);
    }
}
