package co.fesc.watch.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Rutas de datos de la aplicacion (%APPDATA%\FescWatch). */
public final class AppData {

    private AppData() {
    }

    public static Path dir() {
        String appData = System.getenv("APPDATA");
        Path base = (appData == null || appData.isBlank())
                ? Path.of(System.getProperty("user.home"), ".fescwatch")
                : Path.of(appData, "FescWatch");
        try {
            Files.createDirectories(base);
        } catch (IOException ignored) {
            // si no se puede crear, se usara el temporal del sistema
            return Path.of(System.getProperty("java.io.tmpdir"), "FescWatch");
        }
        return base;
    }

    public static Path file(String name) {
        return dir().resolve(name);
    }
}
