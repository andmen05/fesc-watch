package co.fesc.watch.notify;

import co.fesc.watch.core.AppData;
import co.fesc.watch.core.Credentials;
import co.fesc.watch.core.model.Item;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Vínculo con el bot compartido (carpeta bot/). Solo le envía las entregas pendientes
 * y los avisos; el usuario, la contraseña y el token del aula nunca salen del equipo.
 */
public final class Telegram {

    /** Dirección del bot desplegado y su usuario. Vacíos = esta versión no trae Telegram. */
    private static final String BOT = System.getProperty("fesc.bot", "https://fesc-watch-bot.fesc-watch-bot.workers.dev");
    public static final String USUARIO_BOT = System.getProperty("fesc.bot.usuario", "fescwatcbot");

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    /** Un solo hilo: las listas llegan al bot en el orden en que se generaron. */
    private static final ExecutorService COLA = Executors.newSingleThreadExecutor(r -> {
        Thread hilo = new Thread(r, "telegram");
        hilo.setDaemon(true);
        return hilo;
    });

    private static volatile String secreto = cargar();
    /** Última lista aceptada por el bot, para no repetirla en cada actualización. */
    private static volatile String ultima;

    private Telegram() {
    }

    private static Path path() {
        return AppData.file("telegram.bin");
    }

    private static String cargar() {
        try {
            byte[] datos = Files.exists(path()) ? Credentials.descifrar(Files.readAllBytes(path())) : null;
            return datos == null ? null : new String(datos, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean disponible() {
        return !BOT.isBlank();
    }

    public static boolean activo() {
        return disponible() && secreto != null;
    }

    /** Canjea el código que dio el bot. Bloquea: no llamar desde el hilo de Swing. */
    public static String vincular(String codigo) throws Exception {
        JsonObject r = llamar("POST", "/vincular", new Gson().toJson(Map.of("codigo", codigo)), null);
        String nuevo = r.get("secreto").getAsString();
        Files.write(path(), Credentials.cifrar(nuevo.getBytes(StandardCharsets.UTF_8)));
        ultima = null;
        secreto = nuevo;
        return r.get("nombre").getAsString();
    }

    /** Borra los datos en el bot y luego aquí. Bloquea: no llamar desde el hilo de Swing. */
    public static void desvincular() throws Exception {
        String actual = secreto;
        if (actual != null) {
            try {
                llamar("DELETE", "/vinculo", "", actual);
            } catch (SinVinculo yaBorrado) {
                // el bot ya no nos conoce: solo falta limpiar aquí
            }
        }
        borrarLocal();
    }

    /** Al cerrar sesión: limpia aquí de inmediato y avisa al bot en segundo plano. */
    public static void olvidar() {
        String actual = secreto;
        borrarLocal();
        if (actual != null && disponible()) {
            // hilo normal, no daemon: --reset termina enseguida y debe alcanzar a avisar
            new Thread(() -> {
                try {
                    llamar("DELETE", "/vinculo", "", actual);
                } catch (Exception ignorado) {
                    // sin red: queda /desvincular en el bot
                }
            }, "telegram-olvidar").start();
        }
    }

    private static void borrarLocal() {
        secreto = null;
        ultima = null;
        try {
            Files.deleteIfExists(path());
        } catch (IOException ignorado) {
            // nada que limpiar
        }
    }

    /** Deja en el bot las entregas pendientes con fecha futura; él las recuerda con el PC apagado. */
    public static void sincronizar(List<Item> items) {
        if (!activo()) {
            return;
        }
        long ahora = System.currentTimeMillis() / 1000;
        List<Map<String, Object>> entregas = items.stream()
                .filter(i -> i.isPending() && i.due() > ahora)
                .sorted((a, b) -> Long.compare(a.due(), b.due()))
                .limit(300)
                .map(i -> Map.<String, Object>of(
                        "uid", i.uid(),
                        "curso", texto(i.courseName()),
                        "titulo", texto(i.title()),
                        "url", texto(i.url()),
                        "due", i.due()))
                .toList();
        String json = new Gson().toJson(Map.of("entregas", entregas));
        enCola(actual -> {
            if (!json.equals(ultima)) {
                llamar("PUT", "/pendientes", json, actual);
                ultima = json;
            }
        });
    }

    /** Un solo mensaje con todos los avisos. */
    public static void enviar(List<String> avisos) {
        if (activo() && !avisos.isEmpty()) {
            String json = new Gson().toJson(Map.of("texto", String.join("\n\n", avisos)));
            enCola(actual -> llamar("POST", "/avisos", json, actual));
        }
    }

    private interface Tarea {
        void correr(String secreto) throws Exception;
    }

    private static void enCola(Tarea tarea) {
        COLA.execute(() -> {
            String actual = secreto;
            if (actual == null) {
                return;
            }
            try {
                tarea.correr(actual);
            } catch (SinVinculo e) {
                if (actual.equals(secreto)) {
                    borrarLocal(); // lo desvincularon desde Telegram o desde otro equipo
                }
            } catch (Exception ignorado) {
                // sin red: la lista se reintenta en la próxima actualización
            }
        });
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor;
    }

    private static final class SinVinculo extends IOException {
        SinVinculo(String mensaje) {
            super(mensaje);
        }
    }

    private static JsonObject llamar(String metodo, String ruta, String cuerpo, String secreto) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(BOT + ruta))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo));
        if (secreto != null) {
            req.header("Authorization", "Bearer " + secreto);
        }
        HttpResponse<String> resp;
        try {
            resp = HTTP.send(req.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IOException("No pude conectar con el bot. Revisa tu internet.", e);
        }
        if (resp.statusCode() == 401) {
            throw new SinVinculo("Este equipo ya no está vinculado.");
        }
        JsonObject json;
        try {
            json = JsonParser.parseString(resp.body()).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new IOException("El bot no está disponible (HTTP " + resp.statusCode() + ").");
        }
        if (resp.statusCode() != 200) {
            throw new IOException(json.has("error") ? json.get("error").getAsString() : "HTTP " + resp.statusCode());
        }
        return json;
    }
}
