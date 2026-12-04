package mx.montacargasobregon.backend.reportes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import mx.montacargasobregon.backend.equipos.modelo.Equipo;
import mx.montacargasobregon.backend.rentas.modelo.EstadoRenta;
import mx.montacargasobregon.backend.rentas.modelo.Renta;

/**
 * Consultas de solo lectura de los reportes de operación y ocupación (OHU-23).
 * Viven aquí para no cambiar los repositorios de rentas, equipos ni mantenimientos.
 */
public interface ReporteRepository extends Repository<Renta, Long> {

    /** Estado y fecha de inicio de una renta; es todo lo que el reporte necesita de ella. */
    record RentaDelPeriodo(EstadoRenta estado, LocalDate fechaInicio) {
    }

    /** Un equipo y en cuántas rentas del periodo estuvo. */
    record RentasDeEquipo(String numeroUnidad, String marca, String modelo, long rentas) {
    }

    // Equipos que estuvieron en alguna renta (no cancelada) que toca el periodo, aunque sea un día
    @Query("""
        select distinct er.equipo.id from EquipoRenta er
        where er.renta.estado <> mx.montacargasobregon.backend.rentas.modelo.EstadoRenta.CANCELADA
          and er.fase <> mx.montacargasobregon.backend.rentas.modelo.FaseEquipoRenta.CANCELADO
          and er.renta.fechaInicio <= :hasta
          and er.renta.fechaFin >= :desde
        """)
    List<Long> equiposRentadosEntre(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    // La flotilla (todos menos los de baja) más los indicados, aunque ya estén de baja; con su categoría
    @Query("""
        select distinct e from Equipo e
        join fetch e.modelo m
        join fetch m.categoria
        where e.estado <> mx.montacargasobregon.backend.equipos.modelo.EstadoEquipo.BAJA
           or e.id in :ademas
        """)
    List<Equipo> equiposDelReporte(@Param("ademas") Collection<Long> ademas);

    // Equipos con un mantenimiento (no cancelado) abierto en algún momento del periodo
    @Query("""
        select distinct m.equipo.id from Mantenimiento m
        where m.estado <> mx.montacargasobregon.backend.mantenimientos.modelo.EstadoMantenimiento.CANCELADO
          and m.fechaReporte < :finExclusivo
          and (m.fechaFin is null or m.fechaFin >= :inicio)
        """)
    List<Long> equiposEnMantenimientoEntre(@Param("inicio") LocalDateTime inicio,
                                           @Param("finExclusivo") LocalDateTime finExclusivo);

    // Rentas con algún día dentro del periodo, de cualquier estado
    @Query("""
        select new mx.montacargasobregon.backend.reportes.ReporteRepository$RentaDelPeriodo(r.estado, r.fechaInicio)
        from Renta r
        where r.fechaInicio <= :hasta and r.fechaFin >= :desde
        """)
    List<RentaDelPeriodo> rentasEntre(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    // Cuántas rentas (no canceladas) del periodo tuvo cada equipo, de más a menos; los quitados de la renta no cuentan
    @Query("""
        select new mx.montacargasobregon.backend.reportes.ReporteRepository$RentasDeEquipo(
                   e.numeroUnidad, e.modelo.marca, e.modelo.nombre, count(distinct r.id))
        from EquipoRenta er
        join er.renta r
        join er.equipo e
        where r.estado <> mx.montacargasobregon.backend.rentas.modelo.EstadoRenta.CANCELADA
          and er.fase <> mx.montacargasobregon.backend.rentas.modelo.FaseEquipoRenta.CANCELADO
          and r.fechaInicio <= :hasta and r.fechaFin >= :desde
        group by e.id, e.numeroUnidad, e.modelo.marca, e.modelo.nombre
        order by count(distinct r.id) desc, e.numeroUnidad
        """)
    List<RentasDeEquipo> rentasPorEquipoEntre(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    // Fechas de inicio de las rentas no canceladas que empiezan dentro del rango, para la gráfica por mes
    @Query("""
        select r.fechaInicio from Renta r
        where r.estado <> mx.montacargasobregon.backend.rentas.modelo.EstadoRenta.CANCELADA
          and r.fechaInicio between :desde and :hasta
        """)
    List<LocalDate> iniciosDeRentaEntre(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    // Ganancias (criterio 7): lo que se pagó de los contratos en el periodo
    @Query("select coalesce(sum(p.monto), 0) from Pago p where p.fecha between :desde and :hasta")
    BigDecimal pagosEntre(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    // Ganancias (criterio 7): lo que se cobró por daños o reparaciones en el periodo (HU17)
    @Query("select coalesce(sum(c.monto), 0) from Cobro c where c.fecha between :desde and :hasta")
    BigDecimal cobrosEntre(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    @Query("select c.nombre from Categoria c where c.id = :id")
    Optional<String> nombreDeCategoria(@Param("id") Long id);
}