package mx.montacargasobregon.backend.contratos.modelo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mx.montacargasobregon.backend.cotizaciones.modelo.Cotizacion;
import mx.montacargasobregon.backend.rentas.modelo.EstadoRenta;
import mx.montacargasobregon.backend.rentas.modelo.Renta;

/**
 * Contrato que se genera solo al aceptar una cotización (HU-23).
 * Nace Apartado: sus equipos siguen disponibles para otras cotizaciones y todavía no hay renta.
 * El anticipo se puede pagar hasta el día de la fecha límite; si no, al terminar ese día el apartado vence solo.
 */
@Entity
@Table(name = "contratos")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Contrato {

    // El anticipo es el 30 % del total con IVA
    public static final BigDecimal PORCENTAJE_ANTICIPO = new BigDecimal("0.30");
    // Días para pagar el anticipo desde que se aceptó la cotización
    public static final int DIAS_PARA_ANTICIPO = 3;
    // Cancelando con estos días de anticipación o más se devuelve el anticipo; con menos se pierde (HU-26)
    public static final int DIAS_SIN_PENALIZACION = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Ej. CON-0001
    @Column(nullable = false, unique = true, length = 20)
    private String folio;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoContrato estado;

    // Cliente, razón social, equipos, fechas, lugar y precio se leen de la cotización: aceptada ya no cambia.
    // Cada cotización genera un solo contrato
    @OneToOne(optional = false)
    @JoinColumn(name = "cotizacion_id", nullable = false, unique = true)
    private Cotizacion cotizacion;

    @Column(name = "fecha_generacion", nullable = false)
    private LocalDateTime fechaHoraGeneracion;

    // El día de la aceptación + DIAS_PARA_ANTICIPO: último día para pagar el anticipo (cuenta completo)
    @Column(name = "fecha_limite_anticipo", nullable = false)
    private LocalDate fechaLimiteAnticipo;

    // Se guarda para que el detalle, el PDF y los pagos (HU-24) usen siempre el mismo monto
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal anticipo;

    // Los pagos del cliente (HU-24), del más viejo al más nuevo. Se guardan con el contrato
    @OneToMany(mappedBy = "contrato", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("fecha ASC, id ASC")
    private List<Pago> pagos = new ArrayList<>();

    // Por qué y cuándo se canceló (HU-26); vacíos mientras no se cancele. El contrato no se borra
    @Column(name = "motivo_cancelacion", length = 500)
    private String motivoCancelacion;

    @Column(name = "fecha_cancelacion")
    private LocalDateTime fechaHoraCancelacion;

    /** Genera el contrato de la cotización aceptada en ese momento. */
    public Contrato(String folio, Cotizacion cotizacion, LocalDateTime generacion) {
        this.folio = folio;
        this.cotizacion = cotizacion;
        this.fechaHoraGeneracion = generacion;
        this.fechaLimiteAnticipo = generacion.toLocalDate().plusDays(DIAS_PARA_ANTICIPO);
        this.anticipo = cotizacion.getTotal().multiply(PORCENTAJE_ANTICIPO).setScale(2, RoundingMode.HALF_UP);
        this.estado = EstadoContrato.APARTADO;
    }

    /**
     * True si ya terminó el día de la fecha límite: aceptada el 9, se puede pagar hasta el 12 y vence al
     * terminar el 12 («El apartado venció el 12/10»). hoy es la fecha de Sonora (Cotizacion.ZONA_HORARIA).
     */
    public boolean plazoDeAnticipoTerminado(LocalDate hoy) {
        return hoy.isAfter(fechaLimiteAnticipo);
    }

    /** No se pagó el anticipo a tiempo. Quien llama revisa que siga Apartado. */
    public void vencerApartado() {
        this.estado = EstadoContrato.APARTADO_VENCIDO;
    }

    /** Lo que el cliente paga por todo el contrato: el total con IVA de la cotización. */
    public BigDecimal total() {
        return cotizacion.getTotal();
    }

    /** La suma de sus pagos. */
    public BigDecimal pagado() {
        return pagos.stream().map(Pago::getMonto).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Lo que falta por pagar. */
    public BigDecimal pendiente() {
        return total().subtract(pagado());
    }

    /** True si la suma de los pagos ya llega al anticipo: puede ser en uno o en varios pagos. */
    public boolean anticipoCubierto() {
        return pagado().compareTo(anticipo) >= 0;
    }

    /** Agrega un pago. Quien llama revisa el estado y que el monto sea mayor a cero y no pase de lo pendiente. */
    public Pago registrarPago(LocalDate fecha, BigDecimal monto, TipoPago tipo, String nota) {
        Pago pago = new Pago(this, fecha, monto, tipo, nota);
        pagos.add(pago);
        return pago;
    }

    /** El anticipo quedó cubierto: de Apartado pasa a Contratado. Quien llama revisa que siga Apartado. */
    public void contratar() {
        this.estado = EstadoContrato.CONTRATADO;
    }

    /**
     * Se puede cancelar si está Apartado o si su renta sigue Programada (HU-26). renta es la que salió de
     * su cotización, o null si todavía no tiene: con renta manda el estado de ella.
     */
    public boolean puedeCancelarse(Renta renta) {
        if (estado == EstadoContrato.CANCELADO) {
            return false;
        }
        return renta == null ? estado == EstadoContrato.APARTADO : renta.getEstado() == EstadoRenta.PROGRAMADA;
    }

    /** Días que faltan de hoy al día de la entrega; 0 si es hoy o ya pasó. */
    public long diasDeAnticipacion(LocalDate hoy) {
        return Math.max(0, ChronoUnit.DAYS.between(hoy, cotizacion.getFechaHoraEntrega().toLocalDate()));
    }

    /** Política de cancelación (HU-26): true si cancelando hoy se devuelve el anticipo. */
    public boolean devuelveAnticipo(LocalDate hoy) {
        return diasDeAnticipacion(hoy) >= DIAS_SIN_PENALIZACION;
    }

    /** El cliente se arrepintió. Quien llama revisa que se pueda cancelar y que traiga motivo. */
    public void cancelar(String motivo, LocalDateTime cuando) {
        this.estado = EstadoContrato.CANCELADO;
        this.motivoCancelacion = motivo;
        this.fechaHoraCancelacion = cuando;
    }
}
