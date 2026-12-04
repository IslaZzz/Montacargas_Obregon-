package mx.montacargasobregon.backend.reportes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Rango de fechas de un reporte (OHU-23), con los dos días incluidos. */
public record Periodo(LocalDate desde, LocalDate hasta) {

    static final int MAXIMO_DIAS = 366;
    private static final Locale ES_MX = Locale.forLanguageTag("es-MX");

    /** Lee las fechas "2026-10-01" y "2026-10-31"; responde 400 con un mensaje claro si algo no cuadra. */
    public static Periodo de(String desde, String hasta) {
        if (desde == null || desde.isBlank() || hasta == null || hasta.isBlank()) {
            throw error("Elige las fechas Desde y Hasta del reporte");
        }
        LocalDate inicio;
        LocalDate fin;
        try {
            inicio = LocalDate.parse(desde.trim());
            fin = LocalDate.parse(hasta.trim());
        } catch (DateTimeParseException e) {
            throw error("Las fechas deben tener el formato AAAA-MM-DD, por ejemplo 2026-10-01");
        }
        if (inicio.isAfter(fin)) {
            throw error("La fecha Desde no puede ser después de la fecha Hasta");
        }
        if (ChronoUnit.DAYS.between(inicio, fin) + 1 > MAXIMO_DIAS) {
            throw error("El reporte puede abarcar como máximo un año");
        }
        return new Periodo(inicio, fin);
    }

    /** Primer instante del periodo. */
    public LocalDateTime inicio() {
        return desde.atStartOfDay();
    }

    /** Primer instante después del periodo (para comparar con "<"). */
    public LocalDateTime finExclusivo() {
        return hasta.plusDays(1).atStartOfDay();
    }

    /** true si va del día 1 al último día del mismo mes. */
    public boolean esMesCompleto() {
        YearMonth mes = YearMonth.from(desde);
        return desde.getDayOfMonth() == 1 && hasta.equals(mes.atEndOfMonth());
    }

    /** "OCTUBRE 2026" si es un mes completo; si no, "1 OCT 2026 AL 15 NOV 2026". Va en el título del PDF. */
    public String titulo() {
        if (esMesCompleto()) {
            return (desde.getMonth().getDisplayName(TextStyle.FULL, ES_MX) + " " + desde.getYear()).toUpperCase(ES_MX);
        }
        return (corta(desde) + " AL " + corta(hasta)).toUpperCase(ES_MX);
    }

    /** "Octubre2026" si es un mes completo; si no, "2026-10-01_2026-11-15". Va en el nombre del archivo. */
    public String paraArchivo() {
        if (esMesCompleto()) {
            String mes = desde.getMonth().getDisplayName(TextStyle.FULL, ES_MX);
            return Character.toUpperCase(mes.charAt(0)) + mes.substring(1) + desde.getYear();
        }
        return desde + "_" + hasta;
    }

    private static String corta(LocalDate fecha) {
        String mes = fecha.getMonth().getDisplayName(TextStyle.SHORT, ES_MX).replace(".", "");
        return fecha.getDayOfMonth() + " " + mes + " " + fecha.getYear();
    }

    private static ResponseStatusException error(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}
