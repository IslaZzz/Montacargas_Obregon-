package mx.montacargasobregon.backend.revisiones.repositorio;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import mx.montacargasobregon.backend.personal.dto.CargaPorMecanico;
import mx.montacargasobregon.backend.rentas.modelo.Renta;
import mx.montacargasobregon.backend.revisiones.modelo.EstadoRevision;
import mx.montacargasobregon.backend.revisiones.modelo.Revision;
import mx.montacargasobregon.backend.revisiones.modelo.TipoRevision;

public interface RevisionRepository extends JpaRepository<Revision, Long> {

    // Trae de una vez renta, cliente, equipo, modelo y mecánico, en lugar de una consulta por fila.
    // El orden deja juntas las revisiones de la misma renta.
    @Query("""
        select rv from Revision rv
        join fetch rv.equipoRenta er
        join fetch er.renta r
        join fetch r.cliente
        join fetch er.equipo e
        join fetch e.modelo mo
        join fetch mo.categoria
        left join fetch rv.mecanico
        order by rv.fechaProgramada, r.folio, e.numeroUnidad
        """)
    List<Revision> listar();

    // Las revisiones de un mecánico en esos estados, para su lista en la app móvil
    @Query("""
        select rv from Revision rv
        join fetch rv.equipoRenta er
        join fetch er.renta r
        join fetch er.equipo e
        join fetch e.modelo mo
        join fetch mo.categoria
        where rv.mecanico.id = :mecanicoId and rv.estado in :estados
        order by rv.fechaProgramada, e.numeroUnidad
        """)
    List<Revision> buscarPorMecanico(@Param("mecanicoId") Long mecanicoId,
                                     @Param("estados") Collection<EstadoRevision> estados);

    // Cuántas revisiones en esos estados tiene cada mecánico, contadas en la base de datos
    @Query("""
        select new mx.montacargasobregon.backend.personal.dto.CargaPorMecanico(rv.mecanico.id, count(rv))
        from Revision rv
        where rv.mecanico is not null and rv.estado in :estados
        group by rv.mecanico.id
        """)
    List<CargaPorMecanico> contarPorMecanico(@Param("estados") Collection<EstadoRevision> estados);

    // Cuántas revisiones de un mecánico están en esos estados (para no darlo de baja con pendientes)
    long countByMecanicoIdAndEstadoIn(Long mecanicoId, Collection<EstadoRevision> estados);

    // La última revisión de ese tipo y estado de un equipo en una renta: la salida con la que se compara el regreso
    Optional<Revision> findFirstByEquipoRentaIdAndTipoAndEstadoOrderByFechaFinDesc(Long equipoRentaId, TipoRevision tipo,
                                                                                   EstadoRevision estado);

    // Las revisiones de los equipos de una renta, para cancelarlas junto con ella (HU-26)
    List<Revision> findByEquipoRentaRenta(Renta renta);

    // Revisiones de entrada completadas con daños o fallas reportadas para mostrar en el detalle de renta (HU17)
    @Query("""
        select distinct rv from Revision rv
        join fetch rv.equipoRenta er
        join fetch er.equipo e
        join fetch e.modelo
        left join fetch rv.valores
        where er.renta = :renta
          and rv.tipo = mx.montacargasobregon.backend.revisiones.modelo.TipoRevision.ENTRADA
          and rv.estado = mx.montacargasobregon.backend.revisiones.modelo.EstadoRevision.COMPLETADA
          and rv.resultado in (
              mx.montacargasobregon.backend.revisiones.modelo.ResultadoRevision.CON_OBSERVACIONES,
              mx.montacargasobregon.backend.revisiones.modelo.ResultadoRevision.REQUIERE_MANTENIMIENTO
          )
        order by e.numeroUnidad, rv.id
        """)
    List<Revision> buscarDanosEntradaPorRenta(@Param("renta") Renta renta);
}