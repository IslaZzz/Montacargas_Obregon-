package mx.montacargasobregon.backend.equipos.repositorio;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import mx.montacargasobregon.backend.equipos.modelo.Equipo;
import mx.montacargasobregon.backend.equipos.modelo.EstadoEquipo;
import mx.montacargasobregon.backend.rentas.modelo.EstadoRenta;
import mx.montacargasobregon.backend.rentas.modelo.FaseEquipoRenta;

public interface DisponibilidadRepository extends JpaRepository<Equipo, Long> {

    // Equipos de una categoría en estado operativo
    List<Equipo> findByModeloCategoriaIdAndEstadoOrderByNumeroUnidad(Long categoriaId, EstadoEquipo estado);

    List<Equipo> findByEstado(EstadoEquipo estado);

    // Equipos ocupados por una renta: en revisión de entrada, o en una renta activa que se cruza con el rango
    @Query("""
            SELECT DISTINCT er.equipo.id FROM EquipoRenta er
            WHERE er.fase = :revisionEntrada
               OR (er.fase NOT IN :fasesTerminadas
                   AND er.renta.estado IN :estadosActivos
                   AND er.renta.fechaInicio <= :fin
                   AND er.renta.fechaFin >= :inicio)
            """)
    List<Long> idsOcupadosPorRentas(
            @Param("revisionEntrada") FaseEquipoRenta revisionEntrada,
            @Param("fasesTerminadas") List<FaseEquipoRenta> fasesTerminadas,
            @Param("estadosActivos") List<EstadoRenta> estadosActivos,
            @Param("inicio") LocalDate inicio,
            @Param("fin") LocalDate fin);

    // De esos equipos, los que están en una renta activa que se cruza con el rango (SCRUM-113)
    @Query("""
            SELECT DISTINCT er.equipo.id FROM EquipoRenta er
            WHERE er.equipo.id IN :equipoIds
              AND er.fase NOT IN :fasesTerminadas
              AND er.renta.estado IN :estadosActivos
              AND er.renta.fechaInicio <= :fin
              AND er.renta.fechaFin >= :inicio
            """)
    List<Long> idsEnRentas(
            @Param("equipoIds") Collection<Long> equipoIds,
            @Param("fasesTerminadas") List<FaseEquipoRenta> fasesTerminadas,
            @Param("estadosActivos") List<EstadoRenta> estadosActivos,
            @Param("inicio") LocalDate inicio,
            @Param("fin") LocalDate fin);

    @Query("""
            SELECT DISTINCT er.equipo.id FROM EquipoRenta er
            WHERE er.fase NOT IN :fasesTerminadas
              AND er.renta.estado IN :estadosActivos
              AND er.renta.fechaInicio <= :fin
              AND er.renta.fechaFin >= :inicio
            """)
    List<Long> idsEnRentasEntre(
            @Param("fasesTerminadas") List<FaseEquipoRenta> fasesTerminadas,
            @Param("estadosActivos") List<EstadoRenta> estadosActivos,
            @Param("inicio") LocalDate inicio,
            @Param("fin") LocalDate fin);

    // SELECT ... FOR UPDATE: deja esos equipos tomados hasta que termine la transacción (SCRUM-113).
    // Siempre en el orden del id, para que dos transacciones con equipos en común no se esperen en círculo
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Equipo e WHERE e.id IN :equipoIds ORDER BY e.id")
    List<Equipo> tomar(@Param("equipoIds") Collection<Long> equipoIds);
}
