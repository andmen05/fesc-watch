package co.fesc.watch.core;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Utilidades de fecha en hora de Colombia. */
public final class Fechas {

    public static final ZoneId ZONA = ZoneId.of("America/Bogota");

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("es-CO"));
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("EEE d MMM", Locale.forLanguageTag("es-CO"));
    private static final DateTimeFormatter DIA_HORA = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.forLanguageTag("es-CO"));
    private static final DateTimeFormatter COMPLETO = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.forLanguageTag("es-CO"));
    private static final DateTimeFormatter CORTO = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es-CO"));

    private Fechas() {
    }

    public static long ahora() {
        return Instant.now().getEpochSecond();
    }

    public static ZonedDateTime zdt(long epochSeconds) {
        return Instant.ofEpochSecond(epochSeconds).atZone(ZONA);
    }

    /** "en 6 h", "en 2 d 4 h", "hace 3 d". */
    public static String relativo(long epochSeconds, long nowSeconds) {
        if (epochSeconds <= 0) {
            return "sin fecha";
        }
        long diff = epochSeconds - nowSeconds;
        boolean past = diff < 0;
        long abs = Math.abs(diff);
        long days = abs / 86_400;
        long hours = (abs % 86_400) / 3_600;
        long minutes = (abs % 3_600) / 60;

        String text;
        if (days > 0) {
            text = days + " d" + (hours > 0 ? " " + hours + " h" : "");
        } else if (hours > 0) {
            text = hours + " h" + (minutes > 0 && hours < 3 ? " " + minutes + " m" : "");
        } else {
            text = Math.max(minutes, 1) + " min";
        }
        return past ? "hace " + text : "en " + text;
    }

    public static String fechaHora(long epochSeconds) {
        return epochSeconds <= 0 ? "sin fecha" : zdt(epochSeconds).format(DIA_HORA);
    }

    public static String fechaHoraCompleta(long epochSeconds) {
        return epochSeconds <= 0 ? "sin fecha" : zdt(epochSeconds).format(COMPLETO);
    }

    public static String fechaCorta(long epochSeconds) {
        return epochSeconds <= 0 ? "" : zdt(epochSeconds).format(CORTO);
    }

    public static String hora(long epochSeconds) {
        return epochSeconds <= 0 ? "" : zdt(epochSeconds).format(HORA);
    }

    public static String dia(long epochSeconds) {
        return epochSeconds <= 0 ? "" : zdt(epochSeconds).format(DIA);
    }

    /** "hoy", "mañana" o "vie 18 dic". */
    public static String diaBonito(long epochSeconds, long nowSeconds) {
        if (epochSeconds <= 0) {
            return "";
        }
        ZonedDateTime target = zdt(epochSeconds);
        ZonedDateTime today = zdt(nowSeconds);
        long days = java.time.temporal.ChronoUnit.DAYS.between(today.toLocalDate(), target.toLocalDate());
        if (days == 0) {
            return "hoy";
        }
        if (days == 1) {
            return "mañana";
        }
        if (days == -1) {
            return "ayer";
        }
        if (days > 1 && days < 7) {
            return target.format(DIA);
        }
        return target.format(CORTO);
    }

    /** Inicio del dia (00:00) en epoch segundos. */
    public static long inicioDelDia(long epochSeconds) {
        return zdt(epochSeconds).toLocalDate().atStartOfDay(ZONA).toEpochSecond();
    }

    /** 1 de enero del anio actual a las 00:00, en epoch segundos. */
    public static long inicioDelAnio() {
        return zdt(System.currentTimeMillis() / 1000)
                .toLocalDate()
                .withDayOfYear(1)
                .atStartOfDay(ZONA)
                .toEpochSecond();
    }

    /**
     * Primer dia del semestre en curso. La FESC arranca el primer semestre en
     * febrero y el segundo en julio (el PDF oficial 2027-1 fija el 8 de febrero
     * y el 4 de junio). En enero se sigue mostrando el segundo semestre del ano
     * anterior para no esconder notas antes de que existan los cursos nuevos.
     */
    public static long inicioSemestre() {
        return inicioSemestre(System.currentTimeMillis() / 1000);
    }

    public static long inicioSemestre(long epochSeconds) {
        ZonedDateTime ahora = zdt(epochSeconds);
        int mes = ahora.getMonthValue();
        int anio = ahora.getYear();
        if (mes >= 7) {
            return java.time.LocalDate.of(anio, 7, 1).atStartOfDay(ZONA).toEpochSecond();
        }
        if (mes >= 2) {
            return java.time.LocalDate.of(anio, 2, 1).atStartOfDay(ZONA).toEpochSecond();
        }
        return java.time.LocalDate.of(anio - 1, 7, 1).atStartOfDay(ZONA).toEpochSecond();
    }

    /** "2026-2", "2027-1", etc., segun el semestre en curso. */
    public static String etiquetaSemestre() {
        ZonedDateTime ahora = zdt(System.currentTimeMillis() / 1000);
        int mes = ahora.getMonthValue();
        if (mes >= 7) {
            return ahora.getYear() + "-2";
        }
        if (mes >= 2) {
            return ahora.getYear() + "-1";
        }
        return (ahora.getYear() - 1) + "-2";
    }

    public static boolean esFinDeSemana(long epochSeconds) {
        var day = zdt(epochSeconds).getDayOfWeek();
        return day == java.time.DayOfWeek.SATURDAY || day == java.time.DayOfWeek.SUNDAY;
    }
}
