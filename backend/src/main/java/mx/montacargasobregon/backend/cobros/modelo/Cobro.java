package mx.montacargasobregon.backend.cobros.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mx.montacargasobregon.backend.equipos.modelo.Equipo;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.usuarios.Usuario;

/**
 * Cargo administrativo por daños o reparaciones vinculado a una renta y al equipo dañado (HU17).
 */
@Entity
@Table(name = "cobros")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Cobro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "renta_id", nullable = false)
    private Renta renta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "equipo_id", nullable = false)
    private Equipo equipo;

    @Column(nullable = false, length = 250)
    private String concepto;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    @Column(nullable = false)
    private LocalDate fecha;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrado_por_id", nullable = false)
    private Usuario registradoPor;

    @Column(name = "registrado_en", nullable = false)
    private LocalDateTime registradoEn;

    public Cobro(Renta renta, Equipo equipo, String concepto, BigDecimal monto, LocalDate fecha,
                 Usuario registradoPor, LocalDateTime registradoEn) {
        this.renta = renta;
        this.equipo = equipo;
        this.concepto = concepto;
        this.monto = monto;
        this.fecha = fecha;
        this.registradoPor = registradoPor;
        this.registradoEn = registradoEn;
    }
}
