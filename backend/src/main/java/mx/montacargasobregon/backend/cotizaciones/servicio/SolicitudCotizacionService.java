package mx.montacargasobregon.backend.cotizaciones.servicio;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.comun.DatosDireccion;
import mx.montacargasobregon.backend.comun.dto.DatosDireccionRequest;
import mx.montacargasobregon.backend.cotizaciones.dto.CrearSolicitudRequest;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.cotizaciones.modelo.SolicitudCotizacion;
import mx.montacargasobregon.backend.cotizaciones.repositorio.SolicitudCotizacionRepository;
import mx.montacargasobregon.backend.equipos.modelo.Categoria;
import mx.montacargasobregon.backend.equipos.repositorio.CategoriaRepository;
import mx.montacargasobregon.backend.equipos.servicio.DisponibilidadService;

@Service
public class SolicitudCotizacionService {

    private final SolicitudCotizacionRepository repositorio;
    private final CategoriaRepository categorias;
    private final DisponibilidadService disponibilidad;

    public SolicitudCotizacionService(SolicitudCotizacionRepository repositorio,
                                      CategoriaRepository categorias,
                                      DisponibilidadService disponibilidad) {
        this.repositorio = repositorio;
        this.categorias = categorias;
        this.disponibilidad = disponibilidad;
    }

    @Transactional
    public SolicitudCotizacion crear(CrearSolicitudRequest datos) {
        // Se compara con la fecha de hoy en Sonora, igual que el resto del sistema
        LocalDate hoy = LocalDate.now(Cotizacion.ZONA_HORARIA);
        if (datos.fechaHoraEntrega().toLocalDate().isBefore(hoy)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La fecha de entrega no puede ser anterior a hoy");
        }
        if (!datos.fechaHoraRecoleccion().isAfter(datos.fechaHoraEntrega())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La recolección debe ser después de la entrega");
        }
        validarSinRepetidos(datos.equipos());

        SolicitudCotizacion solicitud = new SolicitudCotizacion(
                siguienteFolio(),
                datos.nombre().trim(), datos.empresa().trim(), datos.telefono(), datos.correo().trim(),
                direccionEntrega(datos.direccionEntrega()),
                datos.fechaHoraEntrega(), datos.fechaHoraRecoleccion());

        for (CrearSolicitudRequest.Equipo linea : datos.equipos()) {
            Categoria categoria = categorias.findById(linea.categoriaId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "La categoría no existe"));
            validarDisponible(categoria, linea.cantidad(), datos);
            solicitud.agregarEquipo(categoria, linea.cantidad());
        }
        return repositorio.save(solicitud);
    }

    // Sin espacios de más
    private static DatosDireccion direccionEntrega(DatosDireccionRequest d) {
        return new DatosDireccion(d.calle().trim(), d.numero().trim(), d.colonia().trim(), d.ciudad().trim(),
                d.estado().trim(), d.codigoPostal());
    }

    private static void validarSinRepetidos(List<CrearSolicitudRequest.Equipo> equipos) {
        List<Long> ids = equipos.stream().map(CrearSolicitudRequest.Equipo::categoriaId).toList();
        if (new HashSet<>(ids).size() != ids.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Una categoría no puede incluirse dos veces");
        }
    }

    // La disponibilidad pudo cambiar desde que el cliente consultó
    private void validarDisponible(Categoria categoria, int cantidad, CrearSolicitudRequest datos) {
        int libres = disponibilidad.consultar(categoria.getId(), null,
                datos.fechaHoraEntrega().toLocalDate(), datos.fechaHoraRecoleccion().toLocalDate())
                .equipos().size();
        if (cantidad > libres) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, libres == 0
                    ? "Ya no hay equipos de " + categoria.getNombre() + " disponibles en esas fechas"
                    : "Solo hay " + libres + " de " + categoria.getNombre() + " disponibles en esas fechas");
        }
    }

    private String siguienteFolio() {
        return String.format("SOL-%04d", repositorio.ultimoId() + 1);
    }
}