package co.fesc.watch.ui;

import javax.swing.Icon;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Arrays;
import java.util.Map;

/** Iconos sacados de las fuentes de Windows (Fluent → MDL2 → emoji), sin dependencias. */
public final class Icons {

    public static final char INICIO = '';
    public static final char TAREAS = '';
    public static final char CURSOS = '';
    public static final char AGENDA = '';
    public static final char MATERIAL = '';
    public static final char NOTAS = '';
    public static final char CALENDARIO = '';
    public static final char CALCULADORA = '';
    public static final char COMPARTIR = '';
    public static final char SINCRONIZAR = '';
    public static final char CAMPANA = '';
    public static final char AJUSTES = '';
    public static final char SOL = '';
    public static final char LUNA = '';
    public static final char ALERTA = '';
    public static final char CHECK = '';
    public static final char BUSCAR = '';
    public static final char NAVEGADOR = '';

    private static final Map<Character, String> EMOJI = Map.ofEntries(
            Map.entry(INICIO, "⌂"), Map.entry(TAREAS, "☑"), Map.entry(CURSOS, "▤"),
            Map.entry(AGENDA, "▦"), Map.entry(MATERIAL, "□"), Map.entry(NOTAS, "★"),
            Map.entry(CALCULADORA, "∑"), Map.entry(COMPARTIR, "⇪"), Map.entry(SINCRONIZAR, "↻"),
            Map.entry(CAMPANA, "♪"), Map.entry(AJUSTES, "⚙"), Map.entry(SOL, "☀"),
            Map.entry(LUNA, "☽"), Map.entry(ALERTA, "⚠"), Map.entry(CHECK, "✓"),
            Map.entry(BUSCAR, "⌕"), Map.entry(NAVEGADOR, "◎"));

    /** Familia de iconos disponible, o null si solo queda el emoji. Se detecta una vez. */
    private static final String FAMILIA = detectar();

    private Icons() {
    }

    private static String detectar() {
        String[] instaladas = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        for (String familia : new String[]{"Segoe Fluent Icons", "Segoe MDL2 Assets"}) {
            if (Arrays.asList(instaladas).contains(familia)
                    && new Font(familia, Font.PLAIN, 12).canDisplay(INICIO)) {
                return familia;
            }
        }
        return null;
    }

    /** Icono con el glifo dado. color == null: usa el foreground del componente al pintar. */
    public static Icon icon(char glifo, float tamano, Color color) {
        Font fuente = FAMILIA != null ? new Font(FAMILIA, Font.PLAIN, 1).deriveFont(tamano) : null;
        String texto = fuente != null && fuente.canDisplay(glifo)
                ? String.valueOf(glifo)
                : EMOJI.getOrDefault(glifo, "•");
        Font usada = fuente != null && fuente.canDisplay(glifo)
                ? fuente
                : new Font(Font.DIALOG, Font.PLAIN, 1).deriveFont(tamano);
        int lado = Math.round(tamano + 4);
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(usada);
                Color pintar = color != null ? color : c.getForeground();
                if (!c.isEnabled()) {
                    pintar = Theme.textMuted();
                }
                g2.setColor(pintar);
                var fm = g2.getFontMetrics();
                int ancho = fm.stringWidth(texto);
                int base = y + (lado - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(texto, x + (lado - ancho) / 2, base);
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return lado;
            }

            @Override
            public int getIconHeight() {
                return lado;
            }
        };
    }
}
