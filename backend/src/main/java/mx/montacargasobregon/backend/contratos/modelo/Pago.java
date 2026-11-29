package mx.montacargasobregon.backend.contratos.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Un pago que el cliente hizo a su contrato (HU-24). Se registra con Contrato.registrarPago. */
@Entity
@Table(name = "pagos")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "contrato_id", nullable = false)
    private Contrato contrato;

    // El día en que el cliente pagó
    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoPago tipo;

    // Opcional: forma de pago, referencia...
    @Column(length = 200)
    private String nota;

    Pago(Contrato contrato, LocalDate fecha, BigDecimal monto, TipoPago tipo, String nota) {
        this.contrato = contrato;
        this.fecha = fecha;
        this.monto = monto;
        this.tipo = tipo;
        this.nota = nota;
    }
}
