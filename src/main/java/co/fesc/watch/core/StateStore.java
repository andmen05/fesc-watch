package co.fesc.watch.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Memoria del bot: que ya se vio, que ya se aviso y cuando fue la ultima revision.
 * Se guarda como JSON en %APPDATA%\FescWatch\state.json.
 */
public final class StateStore {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Estado acumulado de un elemento del aula. */
    public static final class ItemState {
        public long firstSeen;
        public long modified;
        public long due;
        public boolean submitted;
        public String grade;
        public boolean missed;
        /** El usuario marco "ya lo entregue" por fuera del aula. */
        public boolean marcadoEntregado;
        public List<String> notified = new ArrayList<>();
    }

    /** Que avisos de una fecha oficial ya se mostraron. */
    public static final class EventoState {
        public List<String> notified = new ArrayList<>();
    }

    private long lastCheck;
    private Map<String, ItemState> items = new LinkedHashMap<>();
    private Map<String, EventoState> eventos = new LinkedHashMap<>();
    private boolean silencioNocturno = true;
    private String ultimoResumen;
    /** Avisos mostrados (la campana los lista), el mas reciente al final. */
    private List<String> historial = new ArrayList<>();

    private StateStore() {
    }

    public static StateStore load() {
        Path file = path();
        if (Files.exists(file)) {
            try {
                String json = Files.readString(file, StandardCharsets.UTF_8);
                StateStore loaded = GSON.fromJson(json, StateStore.class);
                if (loaded != null) {
                    if (loaded.items == null) {
                        loaded.items = new LinkedHashMap<>();
                    }
                    if (loaded.eventos == null) {
                        loaded.eventos = new LinkedHashMap<>();
                    }
                    return loaded;
                }
            } catch (Exception ignored) {
                // estado corrupto: se empieza limpio
            }
        }
        return new StateStore();
    }

    public static Path path() {
        return AppData.file("state.json");
    }

    public void save() {
        try {
            Files.writeString(path(), GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // sin permiso de escritura: la app sigue funcionando sin memoria
        }
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public int size() {
        return items.size();
    }

    public ItemState get(String uid) {
        return items.get(uid);
    }

    public void put(String uid, ItemState state) {
        items.put(uid, state);
    }

    // ------------------------------------------------------------- eventos

    public boolean eventosVacio() {
        return eventos.isEmpty();
    }

    public EventoState evento(String uid) {
        return eventos.get(uid);
    }

    public EventoState eventoNuevo(String uid) {
        EventoState estado = new EventoState();
        eventos.put(uid, estado);
        return estado;
    }

    // ------------------------------------------------------------ ajustes

    /** Guarda un aviso y conserva solo los ultimos 50. */
    public void registrarAviso(String linea) {
        if (historial == null) {
            historial = new ArrayList<>();
        }
        historial.add(linea);
        if (historial.size() > 50) {
            historial.subList(0, historial.size() - 50).clear();
        }
    }

    public List<String> historial() {
        return historial == null ? List.of() : historial;
    }

    public boolean silencioNocturno() {
        return silencioNocturno;
    }

    public void silencioNocturno(boolean valor) {
        this.silencioNocturno = valor;
    }

    public String ultimoResumen() {
        return ultimoResumen;
    }

    public void ultimoResumen(String valor) {
        this.ultimoResumen = valor;
    }

    public long lastCheck() {
        return lastCheck;
    }

    public void lastCheck(long value) {
        this.lastCheck = value;
    }

    public void clear() {
        items.clear();
        eventos.clear();
        lastCheck = 0;
        ultimoResumen = null;
    }
}
