package mx.montacargasobregon.backend.reportes;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import mx.montacargasobregon.backend.equipos.modelo.Equipo;
import mx.montacargasobregon.backend.equipos.modelo.EstadoEquipo;
import mx.montacargasobregon.backend.rentas.modelo.EstadoRenta;
import mx.montacargasobregon.backend.reportes.ReporteEquipos.PorCategoria;
import mx.montacargasobregon.backend.reportes.ReporteRentas.EquipoMasRentado;
import mx.montacargasobregon.backend.reportes.ReporteRentas.Ganancias;
import mx.montacargasobregon.backend.reportes.ReporteRentas.PorMes;

/** Calcula los datos de los reportes de operación y ocupación (OHU-23). */
@Service
public class ReporteService {

    // Mínimo de meses que muestra la gráfica del reporte de rentas (el periodo puede abarcar hasta 13)
    static final int MESES_GRAFICA = 6;
    private static final Locale ES_MX = Locale.forLanguageTag("es-MX");

    private final ReporteRepository repositorio;

    public ReporteService(ReporteRepository repositorio) {
        this.repositorio = repositorio;
    }

    /** Equipos rentados contra inactivos en el periodo; con categoriaId, solo los de esa categoría. */
    @Transactional(readOnly = true)
    public ReporteEquipos equipos(Periodo periodo, Long categoriaId) {
        String categoria = null;
        if (categoriaId != null) {
            categoria = repositorio.nombreDeCategoria(categoriaId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No existe esa categoría"));
        }

        Set<Long> rentados = new HashSet<>(repositorio.equiposRentadosEntre(periodo.desde(), periodo.hasta()));
        Set<Long> enMantenimiento = new HashSet<>(
                repositorio.equiposEnMantenimientoEntre(periodo.inicio(), periodo.finExclusivo()));
        // El "in" de la consulta no admite una lista vacía
        List<Equipo> equipos = repositorio.equiposDelReporte(rentados.isEmpty() ? List.of(-1L) : rentados);

        int total = 0;
        int numRentados = 0;
        int numMantenimiento = 0;
        int numFuera = 0;
        // Por categoría: [rentados, total], en orden de aparición
        Map<String, int[]> porCategoria = new LinkedHashMap<>();

        for (Equipo equipo : equipos) {
            if (categoriaId != null && !categoriaId.equals(equipo.getModelo().getCategoria().getId())) {
                continue;
            }
            boolean rentado = rentados.contains(equipo.getId());
            total++;
            if (rentado) {
                numRentados++;
            } else if (enMantenimiento.contains(equipo.getId())) {
                numMantenimiento++;
            } else if (equipo.getEstado() == EstadoEquipo.FUERA_SERVICIO) {
                numFuera++;
            }
            int[] conteo = porCategoria.computeIfAbsent(equipo.getModelo().getCategoria().getNombre(), c -> new int[2]);
            conteo[0] += rentado ? 1 : 0;
            conteo[1]++;
        }

        List<PorCategoria> categorias = new ArrayList<>();
        porCategoria.forEach((nombre, c) ->
                categorias.add(new PorCategoria(nombre, c[0], c[1], ReporteEquipos.porcentaje(c[0], c[1]))));
        categorias.sort(Comparator.comparingInt(PorCategoria::rentados).reversed()
                .thenComparing(Comparator.comparingInt(PorCategoria::ocupacion).reversed())
                .thenComparing(PorCategoria::categoria));

        int inactivos = total - numRentados;
        return new ReporteEquipos(periodo.desde(), periodo.hasta(), categoria, total, numRentados, inactivos,
                inactivos - numMantenimiento - numFuera, numMantenimiento, numFuera,
                ReporteEquipos.porcentaje(numRentados, total), categorias);
    }

    /** Rentas del periodo por estado, el equipo más rentado, las ganancias y las que empezaron cada mes. */
    @Transactional(readOnly = true)
    public ReporteRentas rentas(Periodo periodo) {
        Map<EstadoRenta, Integer> porEstado = new EnumMap<>(EstadoRenta.class);
        for (ReporteRepository.RentaDelPeriodo renta : repositorio.rentasEntre(periodo.desde(), periodo.hasta())) {
            porEstado.merge(renta.estado(), 1, Integer::sum);
        }

        // La gráfica cubre los meses del periodo; si son menos de seis, los seis que terminan en "hasta"
        YearMonth ultimo = YearMonth.from(periodo.hasta());
        YearMonth primero = YearMonth.from(periodo.desde());
        if (primero.isAfter(ultimo.minusMonths(MESES_GRAFICA - 1L))) {
            primero = ultimo.minusMonths(MESES_GRAFICA - 1L);
        }
        Map<YearMonth, Integer> porMes = new LinkedHashMap<>();
        for (YearMonth mes = primero; !mes.isAfter(ultimo); mes = mes.plusMonths(1)) {
            porMes.put(mes, 0);
        }
        repositorio.iniciosDeRentaEntre(primero.atDay(1), ultimo.atEndOfMonth())
                .forEach(inicio -> porMes.merge(YearMonth.from(inicio), 1, Integer::sum));

        // F-90: los meses del periodo se distinguen de los que solo están como contexto
        YearMonth inicioPeriodo = YearMonth.from(periodo.desde());
        List<PorMes> meses = new ArrayList<>();
        porMes.forEach((mes, rentas) -> meses.add(
                new PorMes(mes.toString(), nombreCorto(mes), rentas, !mes.isBefore(inicioPeriodo))));

        int total = porEstado.values().stream().mapToInt(Integer::intValue).sum();
        return new ReporteRentas(periodo.desde(), periodo.hasta(), total,
                porEstado.getOrDefault(EstadoRenta.PROGRAMADA, 0),
                porEstado.getOrDefault(EstadoRenta.EN_CURSO, 0),
                porEstado.getOrDefault(EstadoRenta.CERRADA, 0),
                porEstado.getOrDefault(EstadoRenta.CANCELADA, 0),
                masRentado(periodo),
                new Ganancias(cero(repositorio.pagosEntre(periodo.desde(), periodo.hasta())),
                        cero(repositorio.cobrosEntre(periodo.desde(), periodo.hasta()))),
                meses);
    }

    private static BigDecimal cero(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }

    // El primero de la lista es el que estuvo en más rentas; si otros empatan, se dice cuántos
    private EquipoMasRentado masRentado(Periodo periodo) {
        List<ReporteRepository.RentasDeEquipo> porEquipo =
                repositorio.rentasPorEquipoEntre(periodo.desde(), periodo.hasta());
        if (porEquipo.isEmpty()) {
            return null;
        }
        ReporteRepository.RentasDeEquipo primero = porEquipo.get(0);
        int empatados = (int) porEquipo.stream().skip(1).filter(e -> e.rentas() == primero.rentas()).count();
        return new EquipoMasRentado(primero.numeroUnidad(), primero.marca() + " " + primero.modelo(),
                (int) primero.rentas(), empatados);
    }

    // YearMonth 2026-10 → "oct 2026"
    static String nombreCorto(YearMonth mes) {
        return mes.getMonth().getDisplayName(TextStyle.SHORT, ES_MX).replace(".", "") + " " + mes.getYear();
    }
}