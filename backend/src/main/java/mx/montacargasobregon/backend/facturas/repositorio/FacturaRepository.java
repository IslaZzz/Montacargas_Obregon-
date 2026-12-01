package mx.montacargasobregon.backend.facturas.repositorio;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import mx.montacargasobregon.backend.facturas.dto.FacturaResponse;
import mx.montacargasobregon.backend.facturas.modelo.Factura;

public interface FacturaRepository extends JpaRepository<Factura, Long> {

    // Las facturas del contrato, de la más reciente a la más antigua (HU-25, criterio 5), sin sus archivos
    @Query("""
            select new mx.montacargasobregon.backend.facturas.dto.FacturaResponse(
                f.id, f.nombrePdf, f.nombreXml, f.fechaHora, f.correoEnvio)
            from Factura f
            where f.contrato.id = :contratoId
            order by f.fechaHora desc, f.id desc
            """)
    List<FacturaResponse> resumenDeContrato(@Param("contratoId") Long contratoId);
}