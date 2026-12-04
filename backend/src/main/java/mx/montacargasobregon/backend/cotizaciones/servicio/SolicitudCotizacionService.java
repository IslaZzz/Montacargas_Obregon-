package mx.montacargasobregon.backend.cotizaciones.servicio;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.clientes.repositorio.ClienteRepository;
import mx.montacargasobregon.backend.comun.DatosDireccion;
import mx.montacargasobregon.backend.comun.dto.DatosDireccionRequest;
import mx.montacargasobregon.backend.cotizaciones.dto.CrearSolicitudRequest;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.cotizaciones.modelo.EstadoSolicitud;
import mx.montacargasobregon.backend.cotizaciones.modelo.MotivoDescarte;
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
    private final ClienteRepository clientes;

    public SolicitudCotizacionService(SolicitudCotizacionRepository repositorio,
            CategoriaRepository categorias,
            DisponibilidadService disponibilidad,
            ClienteRepository clientes) {
        this.repositorio = repositorio;
        this.categorias = categorias;
        this.disponibilidad = disponibilidad;
        this.clientes = clientes;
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
                datos.nombre().trim(), datos.apellidoPaterno().trim(), sinVacio(datos.apellidoMaterno()),
                datos.empresa().trim(), datos.telefono(), datos.correo().trim(),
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

    @Transactional(readOnly = true)
    public List<SolicitudCotizacion> listar(EstadoSolicitud estado) {
        return estado == null
                ? repositorio.findAllByOrderByIdDesc()
                : repositorio.findByEstadoOrderByIdDesc(estado);
    }

    @Transactional(readOnly = true)
    public long totalNuevas() {
        return repositorio.countByEstado(EstadoSolicitud.NUEVA);
    }

    @Transactional(readOnly = true)
    public SolicitudCotizacion obtener(Long id) {
        return repositorio.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Solicitud no encontrada"));
    }

    /**
     * Solo una solicitud Nueva se puede convertir o descartar; si no, responde 409.
     */
    @Transactional(readOnly = true)
    public SolicitudCotizacion obtenerNueva(Long id) {
        SolicitudCotizacion solicitud = obtener(id);
        if (solicitud.getEstado() != EstadoSolicitud.NUEVA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La solicitud ya fue convertida o descartada");
        }
        return solicitud;
    }

    /**
     * Clientes registrados que coinciden por correo, teléfono o empresa. Nunca se
     * enlaza uno solo.
     */
    @Transactional(readOnly = true)
    public List<Cliente> candidatos(SolicitudCotizacion solicitud) {
        return clientes.candidatos(solicitud.getCorreo(), solicitud.getTelefono(), solicitud.getEmpresa());
    }

    /** Se llama al guardar la cotización creada desde la solicitud. */
    @Transactional
    public void convertir(Long id, Cotizacion cotizacion) {
        obtenerNueva(id).convertir(cotizacion); // Dentro de la transacción, JPA guarda el cambio solo
    }

    @Transactional
    public SolicitudCotizacion descartar(Long id, MotivoDescarte motivo) {
        SolicitudCotizacion solicitud = obtenerNueva(id);
        solicitud.descartar(motivo);
        return solicitud;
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

    // El apellido materno es opcional: si llega vacío se guarda como nulo
    private static String sinVacio(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}