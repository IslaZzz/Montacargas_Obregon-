package mx.montacargasobregon.backend.facturas.modelo;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import mx.montacargasobregon.backend.contratos.modelo.Contrato;

/**
 * Factura adjuntada a un contrato (HU-25). La elabora la contadora fuera del sistema:
 * aquí solo se guardan su PDF y su XML tal como se subieron, y a qué correo se envió.
 */
@Entity
@Table(name = "facturas")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Factura {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Un contrato puede tener varias facturas
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "contrato_id", nullable = false)
    private Contrato contrato;

    @Column(name = "nombre_pdf", nullable = false, length = 150)
    private String nombrePdf;

    // Máximo 10 MB
    @Lob
    @Column(name = "pdf", nullable = false, columnDefinition = "LONGBLOB")
    private byte[] pdf;

    @Column(name = "nombre_xml", nullable = false, length = 150)
    private String nombreXml;

    // Máximo 10 MB
    @Lob
    @Column(name = "xml", nullable = false, columnDefinition = "LONGBLOB")
    private byte[] xml;

    // Cuándo se adjuntó y se envió
    @Column(name = "fecha", nullable = false)
    private LocalDateTime fechaHora;

    // El correo al que se envió (el del cliente o el que se escribió en el diálogo)
    @Column(name = "correo_envio", nullable = false, length = 150)
    private String correoEnvio;

    public Factura(Contrato contrato, String nombrePdf, byte[] pdf, String nombreXml, byte[] xml,
                   String correoEnvio, LocalDateTime fechaHora) {
        this.contrato = contrato;
        this.nombrePdf = nombrePdf;
        this.pdf = pdf;
        this.nombreXml = nombreXml;
        this.xml = xml;
        this.correoEnvio = correoEnvio;
        this.fechaHora = fechaHora;
    }
}