package co.fesc.watch.core;

import co.fesc.watch.core.model.EventoAcademico;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Calendario oficial de actividades academicas. Se lee de un JSON embebido en el
 * jar y, si existe, se prefiere la copia descargada en %APPDATA%\FescWatch.
 */
public final class CalendarioAcademico {

    private final String periodo;
    private final String modalidad;
    private final LocalDate inicio;
    private final LocalDate fin;
    private final List<EventoAcademico> eventos;

    private CalendarioAcademico(String periodo, String modalidad, LocalDate inicio,
                                LocalDate fin, List<EventoAcademico> eventos) {
        this.periodo = periodo;
        this.modalidad = modalidad;
        this.inicio = inicio;
        this.fin = fin;
        this.eventos = List.copyOf(eventos);
    }

    public String periodo() {
        return periodo;
    }

    public String modalidad() {
        return modalidad;
    }

    public LocalDate inicio() {
        return inicio;
    }

    public LocalDate fin() {
        return fin;
    }

    public List<EventoAcademico> eventos() {
        return eventos;
    }

    public boolean vacio() {
        return eventos.isEmpty();
    }

    /** Carga el calendario disponible. Nunca falla: si no puede, devuelve uno vacio. */
    public static CalendarioAcademico cargar() {
        Path descargado = AppData.file("calendario.json");
        if (Files.exists(descargado)) {
            try {
                CalendarioAcademico leido = desdeJson(Files.readString(descargado, StandardCharsets.UTF_8));
                if (!leido.vacio()) {
                    return leido;
                }
            } catch (Exception ignored) {
                // copia rota: se usa la embebida
            }
        }
        try (InputStream in = CalendarioAcademico.class
                .getResourceAsStream("/calendario/2027-1.json")) {
            if (in != null) {
                return desdeJson(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {
            // sin recurso: la app sigue funcionando sin fechas oficiales
        }
        return sinEventos();
    }

    private static CalendarioAcademico sinEventos() {
        return new CalendarioAcademico("", "", null, null, List.of());
    }

    static CalendarioAcademico desdeJson(String json) {
        JsonObject raiz = JsonParser.parseString(json).getAsJsonObject();
        String periodo = texto(raiz, "periodo");
        String modalidad = texto(raiz, "modalidad");
        LocalDate inicio = fecha(texto(raiz, "inicio"));
        LocalDate fin = fecha(texto(raiz, "fin"));

        List<EventoAcademico> eventos = new ArrayList<>();
        JsonArray lista = raiz.has("eventos") ? raiz.getAsJsonArray("eventos") : new JsonArray();
        for (JsonElement elemento : lista) {
            JsonObject objeto = elemento.getAsJsonObject();
            String categoria = texto(objeto, "categoria");
            LocalDate desde = fecha(texto(objeto, "desde"));
            if (desde == null) {
                continue;
            }
            LocalDate hasta = fecha(texto(objeto, "hasta"));
            if (hasta == null) {
                hasta = desde;
            }
            eventos.add(new EventoAcademico(
                    categoria(categoria),
                    texto(objeto, "titulo"),
                    texto(objeto, "detalle"),
                    desde,
                    hasta));
        }
        return new CalendarioAcademico(periodo, modalidad, inicio, fin, eventos);
    }

    private static String texto(JsonObject objeto, String campo) {
        return objeto.has(campo) && !objeto.get(campo).isJsonNull()
                ? objeto.get(campo).getAsString() : "";
    }

    private static LocalDate fecha(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(valor);
        } catch (Exception e) {
            return null;
        }
    }

    private static EventoAcademico.Categoria categoria(String valor) {
        try {
            return EventoAcademico.Categoria.valueOf(valor.toUpperCase(java.util.Locale.ROOT));
        } catch (Exception e) {
            return EventoAcademico.Categoria.INSTITUCIONAL;
        }
    }
}
