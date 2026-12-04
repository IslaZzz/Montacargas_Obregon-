package mx.montacargasobregon.backend.equipos.historial;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import mx.montacargasobregon.backend.cobros.modelo.Cobro;
import mx.montacargasobregon.backend.equipos.modelo.Equipo;
import mx.montacargasobregon.backend.mantenimientos.modelo.Mantenimiento;
import mx.montacargasobregon.backend.rentas.modelo.EquipoRenta;
import mx.montacargasobregon.backend.revisiones.modelo.Revision;
import mx.montacargasobregon.backend.traslados.modelo.Traslado;

/**
 * Consultas de solo lectura de la ficha y el historial de un equipo (OHU-21).
 * Vive aquí para no cambiar los repositorios de equipos, rentas, mantenimientos, revisiones ni cobros.
 */
public interface HistorialEquipoRepository extends Repository<Equipo, Long> {

    Optional<Equipo> findById(Long id);

    // Rentas en las que salió el equipo: sin las canceladas ni aquellas de las que se quitó
    @Query("""
        select er from EquipoRenta er
        join fetch er.renta r
        join fetch r.cliente
        where er.equipo.id = :equipoId
          and r.estado <> mx.montacargasobregon.backend.rentas.modelo.EstadoRenta.CANCELADA
          and er.fase <> mx.montacargasobregon.backend.rentas.modelo.FaseEquipoRenta.CANCELADO
        """)
    List<EquipoRenta> rentasDelEquipo(@Param("equipoId") Long equipoId);

    // Entregas y recolecciones terminadas de esas rentas, con quién las hizo
    @Query("""
        select t from Traslado t
        left join fetch t.responsable
        where t.renta.id in :rentaIds
          and t.estado = mx.montacargasobregon.backend.traslados.modelo.EstadoTraslado.COMPLETADO
        """)
    List<Traslado> trasladosTerminados(@Param("rentaIds") Collection<Long> rentaIds);

    // Revisiones de salida y de devolución del equipo, sin las canceladas
    @Query("""
        select r from Revision r
        join fetch r.equipoRenta er
        join fetch er.renta
        left join fetch r.mecanico
        where er.equipo.id = :equipoId
          and r.estado <> mx.montacargasobregon.backend.revisiones.modelo.EstadoRevision.CANCELADA
        """)
    List<Revision> revisionesDelEquipo(@Param("equipoId") Long equipoId);

    // Mantenimientos del equipo, sin los cancelados
    @Query("""
        select m from Mantenimiento m
        left join fetch m.mecanico
        left join fetch m.reportadoPor
        where m.equipo.id = :equipoId
          and m.estado <> mx.montacargasobregon.backend.mantenimientos.modelo.EstadoMantenimiento.CANCELADO
        """)
    List<Mantenimiento> mantenimientosDelEquipo(@Param("equipoId") Long equipoId);

    // Cobros por daños registrados a este equipo (HU17)
    @Query("""
        select c from Cobro c
        join fetch c.renta
        join fetch c.registradoPor
        where c.equipo.id = :equipoId
        """)
    List<Cobro> cobrosDelEquipo(@Param("equipoId") Long equipoId);
}
