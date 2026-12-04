package mx.montacargasobregon.backend.cobros.servicio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.clientes.modelo.Cliente;
import mx.montacargasobregon.backend.cobros.dto.CobroResponse;
import mx.montacargasobregon.backend.cobros.dto.CobrosResponse;
import mx.montacargasobregon.backend.cobros.dto.RegistrarCobroRequest;
import mx.montacargasobregon.backend.cobros.modelo.Cobro;
import mx.montacargasobregon.backend.cobros.repositorio.CobroRepository;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.equipos.modelo.Equipo;
import mx.montacargasobregon.backend.rentas.modelo.EquipoRenta;
import mx.montacargasobregon.backend.rentas.modelo.EstadoRenta;
import mx.montacargasobregon.backend.rentas.modelo.FaseEquipoRenta;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.rentas.repositorio.RentaRepository;
import mx.montacargasobregon.backend.usuarios.TipoUsuario;
import mx.montacargasobregon.backend.usuarios.Usuario;
import mx.montacargasobregon.backend.usuarios.repositorio.UsuarioRepository;

/**
 * Cobros administrativos por daños o reparaciones en rentas (HU17).
 * Permite registrar múltiples cargos en rentas EN_CURSO o CERRADA sin alterar el estado de la renta.
 * Solo los registra el auxiliar. No se repite el mismo concepto para el mismo equipo en una renta,
 * el monto lleva máximo dos decimales y la fecha va del inicio de la renta a hoy.
 */
@Service
public class CobroService {

    private final CobroRepository cobroRepository;
    private final RentaRepository rentaRepository;
    private final UsuarioRepository usuarioRepository;

    public CobroService(CobroRepository cobroRepository,
                        RentaRepository rentaRepository,
                        UsuarioRepository usuarioRepository) {
        this.cobroRepository = cobroRepository;
        this.rentaRepository = rentaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional(readOnly = true)
    public CobrosResponse listarPorRenta(Long rentaId) {
        Renta renta = buscarRenta(rentaId);
        List<CobroResponse> lista = cobroRepository.listarPorRenta(renta.getId()).stream()
                .map(CobroResponse::de)
                .toList();
        return new CobrosResponse(
                renta.getId(),
                renta.getFolio(),
                nombreCliente(renta.getCliente()),
                renta.getEstado(),
                lista);
    }

    @Transactional
    public CobroResponse registrar(Long rentaId, RegistrarCobroRequest request, String correoUsuario) {
        Usuario usuario = buscarUsuarioAutorizado(correoUsuario);
        Renta renta = buscarRenta(rentaId);

        if (renta.getEstado() != EstadoRenta.EN_CURSO && renta.getEstado() != EstadoRenta.CERRADA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Solo se pueden registrar cobros en rentas en curso o cerradas.");
        }

        if (request == null || request.equipoId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El equipo dañado es obligatorio.");
        }

        String concepto = request.concepto() == null ? "" : request.concepto().strip();
        if (concepto.isEmpty() || concepto.length() > 250) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    concepto.isEmpty() ? "El concepto es obligatorio." : "El concepto no puede exceder 250 caracteres.");
        }

        if (request.monto() == null || request.monto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El monto debe ser mayor a cero.");
        }
        // E-09: la base guarda dos decimales; uno con más se rechaza en lugar de redondearlo sin avisar
        if (request.monto().stripTrailingZeros().scale() > 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Captura el monto con máximo dos decimales.");
        }

        if (request.fecha() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha del cobro es obligatoria.");
        }
        // E-13: el cobro va del inicio de la renta a hoy
        if (request.fecha().isAfter(LocalDate.now(Cotizacion.ZONA_HORARIA))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha del cobro no puede ser futura.");
        }
        if (renta.getFechaInicio() != null && request.fecha().isBefore(renta.getFechaInicio())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La fecha del cobro no puede ser anterior al inicio de la renta.");
        }

        Equipo equipo = renta.getEquipos().stream()
                .filter(er -> er.getFase() != FaseEquipoRenta.CANCELADO)
                .map(EquipoRenta::getEquipo)
                .filter(e -> e.getId().equals(request.equipoId()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "El equipo seleccionado no pertenece a esta renta."));

        // El mismo daño no se cobra dos veces: otro cargo del mismo equipo lleva otro concepto
        if (cobroRepository.existsByRentaIdAndEquipoIdAndConceptoIgnoreCase(renta.getId(), equipo.getId(), concepto)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ya hay un cobro de " + equipo.getNumeroUnidad() + " con ese concepto en esta renta.");
        }

        Cobro cobro = new Cobro(
                renta,
                equipo,
                concepto,
                request.monto(),
                request.fecha(),
                usuario,
                LocalDateTime.now(Cotizacion.ZONA_HORARIA));

        return CobroResponse.de(cobroRepository.save(cobro));
    }

    private Usuario buscarUsuarioAutorizado(String correoUsuario) {
        if (correoUsuario == null || correoUsuario.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para registrar cobros.");
        }
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(correoUsuario)
                .filter(Usuario::isActivo)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "No tienes permiso para registrar cobros."));
        // HU17, criterio 9: solo el auxiliar registra cobros
        if (usuario.getTipo() != TipoUsuario.AUXILIAR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo el auxiliar puede registrar cobros.");
        }
        return usuario;
    }

    private Renta buscarRenta(Long rentaId) {
        return rentaRepository.findById(rentaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Renta no encontrada"));
    }

    private static String nombreCliente(Cliente c) {
        return c.getEmpresa() != null && !c.getEmpresa().isBlank()
                ? c.getEmpresa()
                : (c.getNombre() + " " + c.getApellidoPaterno()).strip();
    }
}