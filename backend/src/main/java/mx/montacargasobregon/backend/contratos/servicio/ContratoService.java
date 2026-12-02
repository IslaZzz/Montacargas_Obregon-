package mx.montacargasobregon.backend.contratos.servicio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.contratos.dto.ContratoResumenResponse;
import mx.montacargasobregon.backend.contratos.dto.RegistrarPagoRequest;
import mx.montacargasobregon.backend.contratos.modelo.Contrato;
import mx.montacargasobregon.backend.contratos.modelo.EstadoContrato;
import mx.montacargasobregon.backend.contratos.repositorio.ContratoRepository;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.cotizaciones.modelo.EstadoCotizacion;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.rentas.servicio.RentaDeCotizacionService;

/**
 * Genera el contrato al aceptar una cotización y vence los apartados sin anticipo (HU-23).
 * Registra sus pagos; al cubrir el anticipo pasa a Contratado y nace la renta (HU-24).
 */
@Service
public class ContratoService {

    // Las cotizaciones que todavía se pueden aceptar: son las que avisan de un equipo apartado en otra
    private static final Set<EstadoCotizacion> SIN_RESPUESTA = EnumSet.of(
            EstadoCotizacion.BORRADOR, EstadoCotizacion.EN_AUTORIZACION, EstadoCotizacion.ENVIADA);

    // Solo estos aceptan pagos: un Apartado vencido no, y Cancelado (HU-26) tampoco
    private static final Set<EstadoContrato> ACEPTAN_PAGOS = EnumSet.of(
            EstadoContrato.APARTADO, EstadoContrato.CONTRATADO);

    private final ContratoRepository repositorio;
    private final RentaDeCotizacionService rentas;

    public ContratoService(ContratoRepository repositorio, RentaDeCotizacionService rentas) {
        this.repositorio = repositorio;
        this.rentas = rentas;
    }

    /**
     * Genera el contrato de la cotización aceptada, en Apartado; si ya tiene uno, regresa ese.
     * No crea la renta ni bloquea los equipos: eso pasa al registrar el anticipo (HU-24).
     */
    @Transactional
    public Contrato generar(Cotizacion cotizacion) {
        return repositorio.findByCotizacionId(cotizacion.getId()).orElseGet(() -> repositorio.save(
                new Contrato(siguienteFolio(), cotizacion, LocalDateTime.now(Cotizacion.ZONA_HORARIA))));
    }

    /** Obtiene un contrato por su id; si no existe, responde 404. */
    @Transactional(readOnly = true)
    public Contrato obtener(Long id) {
        return repositorio.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contrato no encontrado"));
    }

    /**
     * La lista «Contratos y rentas» (HU-34): todos los contratos, el más nuevo primero, con el estado de su
     * renta. Son dos consultas en total: los contratos con su cliente y las rentas de todas sus cotizaciones.
     */
    @Transactional(readOnly = true)
    public List<ContratoResumenResponse> listar() {
        List<Contrato> contratos = repositorio.findAllConCliente();
        Map<Long, Renta> rentasPorCotizacion = rentas.buscarDeCotizaciones(
                contratos.stream().map(k -> k.getCotizacion().getId()).toList());
        return contratos.stream()
                .map(k -> ContratoResumenResponse.toContratoResumenResponse(k,
                        rentasPorCotizacion.get(k.getCotizacion().getId())))
                .toList();
    }

    /**
     * Registra un pago del contrato (HU-24). El monto debe ser mayor a cero y no pasar de lo pendiente.
     * Cuando la suma de los pagos cubre el anticipo, el contrato pasa de Apartado a Contratado y nace su renta
     * en Programada, una sola vez aunque el anticipo se pague en varias partes.
     */
    @Transactional
    public Contrato registrarPago(Long id, RegistrarPagoRequest datos) {
        Contrato contrato = obtener(id);

        // Si ya pasó la fecha límite, no se paga aunque la tarea todavía no lo haya marcado como vencido
        boolean vencido = contrato.getEstado() == EstadoContrato.APARTADO_VENCIDO
                || (contrato.getEstado() == EstadoContrato.APARTADO
                        && contrato.plazoDeAnticipoTerminado(LocalDate.now(Cotizacion.ZONA_HORARIA)));
        if (vencido) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El apartado venció: ya no se puede pagar");
        }
        if (!ACEPTAN_PAGOS.contains(contrato.getEstado())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este contrato ya no acepta pagos");
        }
        // También lo valida el DTO; aquí queda la regla para cualquiera que llame al servicio
        if (datos.monto() == null || datos.monto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El monto debe ser mayor a cero");
        }
        if (datos.monto().compareTo(contrato.pendiente()) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El monto supera lo pendiente");
        }

        String nota = datos.nota() == null || datos.nota().isBlank() ? null : datos.nota().trim();
        contrato.registrarPago(datos.fecha(), datos.monto(), datos.tipo(), nota);

        if (contrato.getEstado() == EstadoContrato.APARTADO && contrato.anticipoCubierto()) {
            contratar(contrato);
        }
        return contrato; // Dentro de la transacción, JPA guarda el pago y el cambio de estado solo
    }

    /**
     * El anticipo quedó cubierto: el contrato pasa a Contratado y nace su renta en Programada, con la misma
     * lógica de HU-37 (RentaDeCotizacionService.crear).
     * SCRUM-113 (T-29): aquí es donde se apartan los equipos del contrato para sus fechas. Va en la misma
     * transacción que el pago: si algo falla, no se guarda el pago ni el cambio a Contratado.
     */
    private void contratar(Contrato contrato) {
        contrato.contratar();
        rentas.crear(contrato.getCotizacion());
    }

    /** La renta que nació al cubrir el anticipo, si ya tiene. */
    @Transactional(readOnly = true)
    public Optional<Renta> renta(Contrato contrato) {
        return rentas.buscar(contrato.getCotizacion().getId());
    }

    /** El contrato que salió de esa cotización, si ya se generó. */
    @Transactional(readOnly = true)
    public Optional<Contrato> buscarDeCotizacion(Long cotizacionId) {
        return repositorio.findByCotizacionId(cotizacionId);
    }

    /**
     * Pasa a Apartado vencido los apartados que ya terminaron el día de su fecha límite sin anticipo.
     * La regla es Contrato.plazoDeAnticipoTerminado; hoy se toma con la hora de Sonora, aunque el servidor
     * esté en otra zona. Devuelve cuántos cambiaron.
     */
    @Transactional
    public int vencerApartados() {
        LocalDate hoy = LocalDate.now(Cotizacion.ZONA_HORARIA);
        List<Contrato> vencidos = repositorio.findByEstado(EstadoContrato.APARTADO).stream()
                .filter(k -> k.plazoDeAnticipoTerminado(hoy))
                .toList();
        vencidos.forEach(Contrato::vencerApartado);
        return vencidos.size(); // Dentro de la transacción, JPA guarda los cambios solo
    }

    /**
     * Los equipos de la cotización que están en el contrato Apartado de otra cotización aceptada, en fechas
     * que se empalman: muestran «Este equipo está en otra cotización aceptada». Siguen disponibles.
     * Solo aplica a las cotizaciones que todavía se pueden aceptar.
     */
    @Transactional(readOnly = true)
    public Set<Long> equiposEnOtraCotizacionAceptada(Cotizacion c) {
        if (!SIN_RESPUESTA.contains(c.getEstado()) || c.getEquipos().isEmpty()) {
            return Set.of();
        }
        List<Long> equipoIds = c.getEquipos().stream().map(e -> e.getEquipo().getId()).toList();
        // Días completos: del inicio del día de entrega al final del día de recolección
        LocalDateTime desde = c.getFechaHoraEntrega().toLocalDate().atStartOfDay();
        LocalDateTime hasta = c.getFechaHoraRecoleccion().toLocalDate().plusDays(1).atStartOfDay();
        return new HashSet<>(repositorio.equiposEnContratoDeOtraCotizacion(
                EstadoContrato.APARTADO, c.getId(), equipoIds, desde, hasta));
    }

    // CON-0087 -> CON-0088
    private String siguienteFolio() {
        Integer ultimo = repositorio.ultimoNumeroFolio();
        return String.format("CON-%04d", ultimo == null ? 1 : ultimo + 1);
    }
}
