package co.fesc.watch.export;

import co.fesc.watch.core.Fechas;
import co.fesc.watch.core.model.EventoAcademico;
import co.fesc.watch.core.model.Item;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Exporta los vencimientos y las fechas oficiales como archivo .ics (RFC 5545)
 * para importarlos en Google Calendar, iPhone, Outlook, etc. Las horas van en
 * UTC para evitar corrimientos; las fechas de rango van como todo el dia.
 */
public final class IcsExporter {

    private static final DateTimeFormatter UTC =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("yyyyMMdd");

    private IcsExporter() {
    }

    public static Path export(List<Item> items, Path destino) throws IOException {
        return export(items, List.of(), destino);
    }

    public static Path export(List<Item> items, List<EventoAcademico> eventos, Path destino)
            throws IOException {
        Files.writeString(destino, build(items, eventos), StandardCharsets.UTF_8);
        return destino;
    }

    public static String build(List<Item> items) {
        return build(items, List.of());
    }

    public static String build(List<Item> items, List<EventoAcademico> eventos) {
        StringBuilder sb = new StringBuilder();
        sb.append("BEGIN:VCALENDAR\r\n");
        sb.append("VERSION:2.0\r\n");
        sb.append("PRODID:-//FESC Watch//Tareas Aula Virtual//ES\r\n");
        sb.append("CALSCALE:GREGORIAN\r\n");
        sb.append("METHOD:PUBLISH\r\n");
        sb.append("X-WR-CALNAME:FESC - Tareas y fechas oficiales\r\n");
        sb.append("X-WR-TIMEZONE:America/Bogota\r\n");
        sb.append("X-WR-CALDESC:Generado por FESC Watch\r\n");

        String sello = UTC.format(Instant.now());

        for (Item item : items) {
            if (item.due() <= 0) {
                continue;
            }
            String resumen = item.title();
            if (item.courseName() != null && !item.courseName().isBlank()) {
                resumen = resumen + " - " + item.courseName();
            }

            StringBuilder descripcion = new StringBuilder();
            descripcion.append(item.kind().label());
            if (item.courseName() != null) {
                descripcion.append(" | ").append(item.courseName());
            }
            descripcion.append("\nEntrega: ").append(Fechas.fechaHoraCompleta(item.due()));
            if (item.isDone()) {
                descripcion.append("\nEstado: ya entregado");
            }
            if (item.url() != null && !item.url().isBlank()) {
                descripcion.append("\n").append(item.url());
            }

            String uid = item.uid().replace(':', '-') + "@fescwatch";

            sb.append("BEGIN:VEVENT\r\n");
            sb.append("UID:").append(uid).append("\r\n");
            sb.append("DTSTAMP:").append(sello).append("\r\n");
            sb.append("DTSTART:").append(UTC.format(Instant.ofEpochSecond(item.due()))).append("\r\n");
            sb.append("DTEND:").append(UTC.format(Instant.ofEpochSecond(item.due() + 1800))).append("\r\n");
            sb.append("SUMMARY:").append(escape(resumen)).append("\r\n");
            sb.append("DESCRIPTION:").append(escape(descripcion.toString())).append("\r\n");
            if (item.url() != null && !item.url().isBlank()) {
                sb.append("URL:").append(item.url()).append("\r\n");
            }
            if (item.courseName() != null) {
                sb.append("CATEGORIES:").append(escape(item.courseName())).append("\r\n");
            }
            sb.append("SEQUENCE:0\r\n");
            sb.append("STATUS:CONFIRMED\r\n");
            sb.append("TRANSP:OPAQUE\r\n");

            sb.append(alarma("-PT24H", "Vence mañana: " + resumen));
            sb.append(alarma("-PT6H", "Vence en 6 horas: " + resumen));
            sb.append(alarma("-PT1H", "Vence en 1 hora: " + resumen));

            sb.append("END:VEVENT\r\n");
        }

        LocalDate hoy = LocalDate.now(Fechas.ZONA);
        for (EventoAcademico evento : eventos) {
            if (evento.hasta().isBefore(hoy)) {
                continue;
            }
            String resumen = evento.titulo();
            StringBuilder descripcion = new StringBuilder();
            descripcion.append(evento.categoria().label())
                    .append(" | ").append(evento.rangoBonito());
            if (evento.detalle() != null && !evento.detalle().isBlank()) {
                descripcion.append("\n").append(evento.detalle());
            }

            String uid = "academico-" + Math.abs(evento.uid().hashCode()) + "@fescwatch";

            sb.append("BEGIN:VEVENT\r\n");
            sb.append("UID:").append(uid).append("\r\n");
            sb.append("DTSTAMP:").append(sello).append("\r\n");
            sb.append("DTSTART;VALUE=DATE:").append(DIA.format(evento.desde())).append("\r\n");
            sb.append("DTEND;VALUE=DATE:").append(DIA.format(evento.hasta().plusDays(1))).append("\r\n");
            sb.append("SUMMARY:").append(escape(resumen)).append("\r\n");
            sb.append("DESCRIPTION:").append(escape(descripcion.toString())).append("\r\n");
            sb.append("CATEGORIES:").append(escape("FESC " + evento.categoria().label())).append("\r\n");
            sb.append("SEQUENCE:0\r\n");
            sb.append("STATUS:CONFIRMED\r\n");
            sb.append("TRANSP:TRANSPARENT\r\n");

            if (evento.categoria() == EventoAcademico.Categoria.MATRICULA) {
                sb.append(alarma("-P7D", "En una semana: " + resumen));
                sb.append(alarma("-P3D", "Faltan 3 días: " + resumen));
                sb.append(alarma("-P1D", "Mañana: " + resumen));
            } else if (evento.categoria() == EventoAcademico.Categoria.EVALUACION) {
                sb.append(alarma("-P3D", "Faltan 3 días: " + resumen));
                sb.append(alarma("-P1D", "Mañana: " + resumen));
            } else {
                sb.append(alarma("-P1D", "Mañana: " + resumen));
            }

            sb.append("END:VEVENT\r\n");
        }

        sb.append("END:VCALENDAR\r\n");

        return plegar(sb.toString());
    }

    private static String alarma(String disparo, String texto) {
        return "BEGIN:VALARM\r\n"
                + "TRIGGER:" + disparo + "\r\n"
                + "ACTION:DISPLAY\r\n"
                + "DESCRIPTION:" + escape(texto) + "\r\n"
                + "END:VALARM\r\n";
    }

    /** Escapa comas, punto y coma, barras y saltos de linea segun RFC 5545. */
    private static String escape(String valor) {
        if (valor == null) {
            return "";
        }
        return valor
                .replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n")
                .replace("\r", "\\n");
    }

    /** Parte las lineas a 73 octetos sin romper caracteres UTF-8. */
    private static String plegar(String contenido) {
        StringBuilder salida = new StringBuilder();
        for (String linea : contenido.split("\r\n", -1)) {
            if (linea.getBytes(StandardCharsets.UTF_8).length <= 75) {
                salida.append(linea).append("\r\n");
                continue;
            }
            StringBuilder actual = new StringBuilder();
            int bytes = 0;
            for (int i = 0; i < linea.length(); ) {
                int cp = linea.codePointAt(i);
                String caracter = new String(Character.toChars(cp));
                int largo = caracter.getBytes(StandardCharsets.UTF_8).length;
                if (bytes + largo > 73) {
                    salida.append(actual).append("\r\n ");
                    actual.setLength(0);
                    bytes = 1;
                }
                actual.append(caracter);
                bytes += largo;
                i += Character.charCount(cp);
            }
            salida.append(actual).append("\r\n");
        }
        return salida.toString();
    }
}
