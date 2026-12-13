package co.fesc.watch.core;

import co.fesc.watch.core.model.Course;
import co.fesc.watch.core.model.Item;
import com.google.gson.Gson;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Guarda la ultima foto del aula para que la ventana abra con datos al instante. */
public final class Cache {

    public record Snapshot(List<Course> courses, List<Item> items, long fetchedAt) {
    }

    private static final Gson GSON = new Gson();

    private Cache() {
    }

    public static Path path() {
        return AppData.file("snapshot.json");
    }

    public static void save(Snapshot snapshot) {
        try {
            Files.writeString(path(), GSON.toJson(snapshot), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            // opcional
        }
    }

    public static Snapshot load() {
        Path file = path();
        if (!Files.exists(file)) {
            return null;
        }
        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            Snapshot snapshot = GSON.fromJson(json, Snapshot.class);
            if (snapshot != null && snapshot.items() != null) {
                return snapshot;
            }
        } catch (Exception ignored) {
            // cache corrupta
        }
        return null;
    }

    public static void clear() {
        try {
            Files.deleteIfExists(path());
        } catch (IOException ignored) {
            // nada
        }
    }
}
