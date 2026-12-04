package mx.montacargasobregon.backend.cobros.repositorio;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import mx.montacargasobregon.backend.cobros.modelo.Cobro;

public interface CobroRepository extends JpaRepository<Cobro, Long> {

    @Query("""
            select c from Cobro c
            join fetch c.equipo e
            join fetch e.modelo
            join fetch c.registradoPor
            where c.renta.id = :rentaId
            order by c.registradoEn desc, c.id desc
            """)
    List<Cobro> listarPorRenta(@Param("rentaId") Long rentaId);

    boolean existsByRentaId(Long rentaId);

    /** Ya hay un cobro del mismo equipo con el mismo concepto en la renta (sin distinguir mayúsculas). */
    boolean existsByRentaIdAndEquipoIdAndConceptoIgnoreCase(Long rentaId, Long equipoId, String concepto);

    @Query("select distinct c.renta.id from Cobro c where c.renta.id in :rentaIds")
    Set<Long> findRentaIdsConCobro(@Param("rentaIds") Collection<Long> rentaIds);
}