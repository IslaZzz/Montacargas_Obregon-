package mx.montacargasobregon.backend.rentas.historial;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Resumen del mes del historial de rentas (OHU-22). */
@Service
public class HistorialRentasService {

    // La oficina está en Cd. Obregón: "este mes" se cuenta con su hora
    private static final ZoneId ZONA_HORARIA = ZoneId.of("America/Hermosillo");

    private final HistorialRentasRepository repositorio;

    public HistorialRentasService(HistorialRentasRepository repositorio) {
        this.repositorio = repositorio;
    }

    /** Resumen del mes indicado ("2026-12"); sin mes, el del mes en curso. */
    @Transactional(readOnly = true)
    public ResumenMesResponse resumen(String mes) {
        return resumen(mes, LocalDate.now(ZONA_HORARIA));
    }

    /** Igual que {@link #resumen(String)}, con la fecha de hoy indicada (para las pruebas). */
    @Transactional(readOnly = true)
    public ResumenMesResponse resumen(String mes, LocalDate hoy) {
        YearMonth periodo = leerMes(mes, hoy);

        Set<Long> rentados = new HashSet<>(
                repositorio.equiposRentadosEntre(periodo.atDay(1), periodo.atEndOfMonth()));
        // Disponibles: los operativos que no salieron ningún día del mes; uno en mantenimiento no cuenta
        int disponibles = (int) repositorio.equiposOperativos().stream()
                .filter(id -> !rentados.contains(id))
                .count();

        return new ResumenMesResponse(periodo.toString(), rentados.size(), disponibles);
    }

    private static YearMonth leerMes(String mes, LocalDate hoy) {
        if (mes == null || mes.isBlank()) {
            return YearMonth.from(hoy);
        }
        try {
            return YearMonth.parse(mes.trim());
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El mes debe tener el formato AAAA-MM, por ejemplo 2026-12");
        }
    }
}