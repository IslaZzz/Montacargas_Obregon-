package mx.montacargasobregon.backend.rentas.historial;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import mx.montacargasobregon.backend.rentas.modelo.Renta;

/**
 * Consultas de solo lectura del historial de rentas (OHU-22).
 * Vive aquí para no cambiar RentaRepository.java ni EquipoRepository.java.
 */
public interface HistorialRentasRepository extends Repository<Renta, Long> {

    // Equipos que estuvieron en alguna renta (no cancelada) que toca el periodo, aunque sea un día
    @Query("""
        select distinct er.equipo.id from EquipoRenta er
        where er.renta.estado <> mx.montacargasobregon.backend.rentas.modelo.EstadoRenta.CANCELADA
          and er.fase <> mx.montacargasobregon.backend.rentas.modelo.FaseEquipoRenta.CANCELADO
          and er.renta.fechaInicio <= :hasta
          and er.renta.fechaFin >= :desde
        """)
    List<Long> equiposRentadosEntre(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    // Equipos que se pueden rentar hoy: ni en mantenimiento, ni fuera de servicio, ni dados de baja
    @Query("""
        select e.id from Equipo e
        where e.estado = mx.montacargasobregon.backend.equipos.modelo.EstadoEquipo.OPERATIVO
        """)
    List<Long> equiposOperativos();
}