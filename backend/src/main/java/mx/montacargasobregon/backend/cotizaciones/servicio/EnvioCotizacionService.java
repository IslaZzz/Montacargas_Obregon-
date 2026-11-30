package mx.montacargasobregon.backend.cotizaciones.servicio;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.comun.CorreoService;
import mx.montacargasobregon.backend.cotizaciones.dto.EnvioCorreoRequest;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.cotizaciones.modelo.EstadoCotizacion;

/**
 * Envío de la cotización por correo (HU-19).
 * Va aparte de CotizacionService para no crear una dependencia circular con CotizacionPdfService.
 * Sin @Transactional: no se deja una transacción abierta mientras responde el servidor de correo.
 */
@Service
public class EnvioCotizacionService {

    private final CotizacionService cotizacionService;
    private final CotizacionPdfService cotizacionPdfService;
    private final CorreoService correoService;

    public EnvioCotizacionService(CotizacionService cotizacionService,
                                  CotizacionPdfService cotizacionPdfService,
                                  CorreoService correoService) {
        this.cotizacionService = cotizacionService;
        this.cotizacionPdfService = cotizacionPdfService;
        this.correoService = correoService;
    }

    /**
     * Manda el PDF por correo. Todo se valida antes de enviar: si algo no permite pasarla a Enviada,
     * el cliente no recibe nada. Si era Borrador, después del envío pasa a Enviada;
     * si el correo falla (502 o 503), el estado no cambia.
     */
    public void enviarPorCorreo(Long id, EnvioCorreoRequest datos) {
        Cotizacion cotizacion = cotizacionService.obtener(id);

        // Se envía un Borrador con el precio listo, o una Enviada que se reenvía
        EstadoCotizacion estado = cotizacion.getEstado();
        boolean enviada = estado == EstadoCotizacion.ENVIADA;
        boolean borradorListo = estado == EstadoCotizacion.BORRADOR
                && cotizacion.isPrecioDefinido();
        if (!enviada && !borradorListo) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Esta cotización no se puede enviar en su estado actual.");
        }

        // Las mismas reglas del PATCH /estado (equipos, descuento autorizado...), antes de mandar nada
        if (!enviada) {
            cotizacionService.validarCambioDeEstado(id, EstadoCotizacion.ENVIADA);
        }

        // Responde 409 si está en autorización o no tiene equipos
        var pdf = cotizacionPdfService.generar(id);

        correoService.enviarConPdf(
                datos.para().trim(),
                datos.asunto().trim(),
                datos.mensaje(),
                pdf.nombre(),
                pdf.contenido());

        // Solo después de que el correo salió, pasa a Enviada (HU-19, criterio 6)
        if (!enviada) {
            cotizacionService.cambiarEstado(id, EstadoCotizacion.ENVIADA);
        }
    }
}
