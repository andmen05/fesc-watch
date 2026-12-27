package co.fesc.watch.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * Abrir la app al iniciar Windows, en la bandeja. Es el mismo acceso directo que crean
 * el instalador y autostart.cmd, así que los tres se entienden entre sí.
 */
public final class Arranque {

    private Arranque() {
    }

    /** Ruta del .exe instalado o portable; null si se ejecuta desde el jar. */
    private static String exe() {
        return System.getProperty("jpackage.app-path");
    }

    private static Path acceso() {
        String appData = System.getenv("APPDATA");
        return appData == null ? null : Path.of(appData, "Microsoft", "Windows", "Start Menu",
                "Programs", "Startup", "FESC Watch.lnk");
    }

    public static boolean disponible() {
        return exe() != null && acceso() != null;
    }

    public static boolean activo() {
        Path acceso = acceso();
        return acceso != null && Files.exists(acceso);
    }

    /** Tarda cerca de un segundo: no llamar desde el hilo de Swing. */
    public static void cambiar(boolean activar) throws IOException {
        if (!activar) {
            Files.deleteIfExists(acceso());
            return;
        }
        // Las rutas van por variables de entorno: así un apóstrofo en el nombre no rompe el comando.
        ProcessBuilder ps = new ProcessBuilder("powershell", "-NoProfile", "-Command",
                "$s = (New-Object -ComObject WScript.Shell).CreateShortcut($env:FW_LNK);"
                        + "$s.TargetPath = $env:FW_EXE; $s.Arguments = '--tray';"
                        + "$s.WorkingDirectory = Split-Path $env:FW_EXE; $s.Save()");
        ps.environment().put("FW_LNK", acceso().toString());
        ps.environment().put("FW_EXE", exe());
        ps.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD);
        try {
            Process p = ps.start();
            if (!p.waitFor(20, TimeUnit.SECONDS)) {
                p.destroyForcibly();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (!activo()) {
            throw new IOException("Windows no dejó crear el acceso directo de inicio.");
        }
    }
}
