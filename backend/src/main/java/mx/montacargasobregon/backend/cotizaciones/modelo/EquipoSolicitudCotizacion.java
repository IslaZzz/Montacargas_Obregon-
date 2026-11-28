package mx.montacargasobregon.backend.cotizaciones.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mx.montacargasobregon.backend.equipos.modelo.Categoria;

/** Una línea de la solicitud: cuántos equipos de una categoría pidió el cliente. */
@Entity
@Table(name = "equipos_solicitud_cotizacion")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EquipoSolicitudCotizacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "solicitud_id", nullable = false)
    private SolicitudCotizacion solicitud;

    @ManyToOne(optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    @Column(nullable = false)
    private int cantidad;

    // Sin public: solo la solicitud crea sus líneas, con agregarEquipo
    EquipoSolicitudCotizacion(SolicitudCotizacion solicitud, Categoria categoria, int cantidad) {
        this.solicitud = solicitud;
        this.categoria = categoria;
        this.cantidad = cantidad;
    }
}