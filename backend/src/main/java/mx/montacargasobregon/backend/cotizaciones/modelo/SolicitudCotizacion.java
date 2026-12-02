package mx.montacargasobregon.backend.cotizaciones.modelo;

import java.time.LocalDateTime;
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
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mx.montacargasobregon.backend.comun.DatosDireccion;
import mx.montacargasobregon.backend.equipos.modelo.Categoria;

/** Solicitud que un cliente envía desde la página pública, sin cuenta. La oficina la convierte en cotización. */
@Entity
@Table(name = "solicitudes_cotizacion")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SolicitudCotizacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String folio;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(name = "apellido_paterno", nullable = false, length = 50)
    private String apellidoPaterno;

    // Opcional: no todas las personas tienen apellido materno
    @Column(name = "apellido_materno", length = 50)
    private String apellidoMaterno;

    @Column(nullable = false, length = 150)
    private String empresa;

    @Column(nullable = false, length = 10)
    private String telefono;

    @Column(nullable = false, length = 150)
    private String correo;

    // Dirección de entrega por partes, igual que la de la cotización
    @OneToOne(optional = false, cascade = {CascadeType.PERSIST, CascadeType.MERGE}, orphanRemoval = true)
    @JoinColumn(name = "direccion_entrega_id", nullable = false)
    private DatosDireccion direccionEntrega;

    @Column(name = "fecha_hora_entrega", nullable = false)
    private LocalDateTime fechaHoraEntrega;

    @Column(name = "fecha_hora_recoleccion", nullable = false)
    private LocalDateTime fechaHoraRecoleccion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoSolicitud estado;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    // Categorías pedidas, cada una con su cantidad; se guardan junto con la solicitud
    @OneToMany(mappedBy = "solicitud", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, orphanRemoval = true)
    private List<EquipoSolicitudCotizacion> equipos = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "motivo_descarte", length = 20)
    private MotivoDescarte motivoDescarte;

    // La cotización que salió de esta solicitud; queda vacía mientras la solicitud no se convierta
    @OneToOne
    @JoinColumn(name = "cotizacion_id")
    private Cotizacion cotizacion;

    /** Toda solicitud nueva entra con estado «Nueva». Los equipos se agregan con agregarEquipo. */
    public SolicitudCotizacion(String folio, String nombre, String apellidoPaterno, String apellidoMaterno,
                               String empresa, String telefono, String correo,
                               DatosDireccion direccionEntrega,
                               LocalDateTime fechaHoraEntrega, LocalDateTime fechaHoraRecoleccion) {
        this.folio = folio;
        this.nombre = nombre;
        this.apellidoPaterno = apellidoPaterno;
        this.apellidoMaterno = apellidoMaterno;
        this.empresa = empresa;
        this.telefono = telefono;
        this.correo = correo;
        this.direccionEntrega = direccionEntrega;
        this.fechaHoraEntrega = fechaHoraEntrega;
        this.fechaHoraRecoleccion = fechaHoraRecoleccion;
        this.estado = EstadoSolicitud.NUEVA;
        this.fechaCreacion = LocalDateTime.now(Cotizacion.ZONA_HORARIA);
    }

    /** Nombre, apellido paterno y, si lo hay, apellido materno. */
    public String getNombreCompleto() {
        return apellidoMaterno == null
                ? nombre + " " + apellidoPaterno
                : nombre + " " + apellidoPaterno + " " + apellidoMaterno;
    }

    public void agregarEquipo(Categoria categoria, int cantidad) {
        this.equipos.add(new EquipoSolicitudCotizacion(this, categoria, cantidad));
    }

    public void convertir(Cotizacion cotizacion) {
        this.cotizacion = cotizacion;
        this.estado = EstadoSolicitud.CONVERTIDA;
    }

    public void descartar(MotivoDescarte motivo) {
        this.motivoDescarte = motivo;
        this.estado = EstadoSolicitud.DESCARTADA;
    }
}