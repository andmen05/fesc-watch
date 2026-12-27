package co.fesc.watch.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.UIManager;
import java.awt.Color;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Tema visual: sigue el modo oscuro/claro de Windows y aplica FlatLaf. */
public final class Theme {

    public static final Color ACENTO = new Color(0xE1, 0x1D, 0x48);
    public static final Color ACENTO_SUAVE = new Color(0x7B, 0x14, 0x20);
    public static final Color VERDE = new Color(0x22, 0xC5, 0x5E);
    public static final Color AMBAR = new Color(0xE0, 0xA1, 0x06);
    public static final Color ROJO = new Color(0xEF, 0x44, 0x44);
    public static final Color AZUL = new Color(0x3B, 0x82, 0xF6);
    public static final Color MORADO = new Color(0x7E, 0x57, 0xC2);
    public static final Color TEAL = new Color(0x1C, 0x8C, 0x8C);

    private static final Color[] PALETA = {
            ACENTO, AZUL, VERDE, MORADO, AMBAR, TEAL,
            new Color(0xD9, 0x5B, 0x2B), new Color(0x6C, 0x8E, 0x23),
            new Color(0xB0, 0x3A, 0xA0), new Color(0x2C, 0x6E, 0xA8)
    };

    private static boolean oscuro;

    private Theme() {
    }

    public static boolean isDark() {
        return oscuro;
    }

    public static Color courseColor(long courseId, int index) {
        if (courseId < 0) {
            return ACENTO;
        }
        int slot = index >= 0 ? index : (int) Math.floorMod(courseId, PALETA.length);
        return PALETA[Math.floorMod(slot, PALETA.length)];
    }

    public static Color texto() {
        return oscuro ? new Color(0xE6EAF2) : new Color(0x141821);
    }

    public static Color textMuted() {
        return oscuro ? new Color(0x8A93A6) : new Color(0x5D6675);
    }

    public static Color cardBackground() {
        return oscuro ? new Color(0x161A21) : Color.WHITE;
    }

    public static Color cardBackgroundAlt() {
        return oscuro ? new Color(0x1B212B) : new Color(0xF1F3F6);
    }

    /** Fondo de hover y de fila activa. */
    public static Color hover() {
        return cardBackgroundAlt();
    }

    /** Superficie elevada (popups, tarjeta de usuario). */
    public static Color elevado() {
        return cardBackgroundAlt();
    }

    public static Color sidebarFondo() {
        return oscuro ? new Color(0x11151B) : Color.WHITE;
    }

    public static Color borde() {
        return oscuro ? new Color(0x232A36) : new Color(0xE3E6EB);
    }

    public static Color fondo() {
        return oscuro ? new Color(0x0E1116) : new Color(0xF6F7F9);
    }

    public static Color peligro() {
        return ROJO;
    }

    public static Color alerta() {
        return AMBAR;
    }

    public static Color exito() {
        return VERDE;
    }

    public static Color info() {
        return AZUL;
    }

    /** Aplica el tema elegido en la app o, si es null, el de Windows. */
    public static void install(Boolean elegido) {
        apply(elegido != null ? elegido : windowsDark());
    }

    public static void toggle() {
        apply(!oscuro);
    }

    public static void apply(boolean dark) {
        oscuro = dark;
        Map<String, String> extra = new LinkedHashMap<>();
        extra.put("@accentColor", "#E11D48");
        extra.put("@background", dark ? "#0E1116" : "#F6F7F9");
        extra.put("@foreground", dark ? "#E6EAF2" : "#141821");
        extra.put("Component.arc", "14");
        extra.put("Button.arc", "12");
        extra.put("TextComponent.arc", "10");
        extra.put("ProgressBar.arc", "10");
        extra.put("ScrollBar.thumbArc", "999");
        extra.put("ScrollBar.thumbInsets", "2,2,2,2");
        extra.put("ScrollBar.width", "12");
        extra.put("Component.focusWidth", "1");
        extra.put("Component.innerFocusWidth", "1");
        extra.put("TabbedPane.tabHeight", "36");
        extra.put("Table.showHorizontalLines", "true");
        extra.put("Table.showVerticalLines", "false");
        FlatLaf.setGlobalExtraDefaults(extra);

        JFrame.setDefaultLookAndFeelDecorated(true);
        JDialog.setDefaultLookAndFeelDecorated(true);

        FlatLaf.setup(dark ? new FlatDarkLaf() : new FlatLightLaf());
        FlatLaf.updateUI();
    }

    /** Lee el registro de Windows: AppsUseLightTheme == 0 significa modo oscuro. */
    public static boolean windowsDark() {
        try {
            Process process = new ProcessBuilder("reg", "query",
                    "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                    "/v", "AppsUseLightTheme")
                    .redirectErrorStream(true)
                    .start();
            String out;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                out = reader.lines().reduce("", (a, b) -> a + b + "\n");
            }
            process.waitFor(3, TimeUnit.SECONDS);
            if (out.contains("0x0")) {
                return true;
            }
            if (out.contains("0x1")) {
                return false;
            }
        } catch (Exception ignored) {
            // si falla la lectura, se usa claro
        }
        return false;
    }
}
