package co.fesc.watch.notify;

import co.fesc.watch.ui.Marca;

import javax.swing.SwingUtilities;
import java.awt.AWTException;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BaseMultiResolutionImage;
import java.awt.image.BufferedImage;
import java.util.stream.IntStream;

/** Icono en la bandeja de Windows con un punto rojo si hay pendientes. */
public final class TrayManager {

    private static TrayIcon icono;
    private static int pendientes;
    private static javax.swing.Timer destello;

    private TrayManager() {
    }

    public static boolean isSupported() {
        return SystemTray.isSupported();
    }

    /** Un clic (izquierdo o derecho) abre el panel; doble clic o Enter, la ventana. */
    public static synchronized void install(Runnable panel, Runnable abrir) {
        if (!isSupported() || icono != null) {
            return;
        }
        icono = new TrayIcon(pintar(0, false), "FESC Watch");
        icono.setImageAutoSize(true);
        icono.addActionListener(e -> abrir.run());
        icono.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                if (e.getClickCount() < 2) {
                    SwingUtilities.invokeLater(panel);
                }
            }
        });

        try {
            SystemTray.getSystemTray().add(icono);
        } catch (AWTException e) {
            icono = null;
        }
    }

    public static synchronized void setPending(int cantidad) {
        pendientes = cantidad;
        if (icono == null) {
            return;
        }
        icono.setImage(pintar(cantidad, false));
        icono.setToolTip(cantidad > 0
                ? "FESC Watch \u2014 " + cantidad + " pendiente(s)"
                : "FESC Watch \u2014 todo al dia");
    }

    public static int pending() {
        return pendientes;
    }

    public static void message(String titulo, String cuerpo) {
        if (icono != null) {
            icono.displayMessage(titulo, cuerpo, TrayIcon.MessageType.NONE);
        }
    }

    /**
     * Aviso que no se puede perder: icono rojo parpadeando y globo de advertencia.
     * Se usa a las 24 h o menos de un vencimiento.
     */
    public static synchronized void urgent(String titulo, String cuerpo) {
        if (icono == null) {
            return;
        }
        if (destello != null) {
            destello.stop();
        }
        icono.setImage(pintar(pendientes, true));
        icono.displayMessage(titulo, cuerpo, TrayIcon.MessageType.WARNING);

        int[] paso = {0};
        destello = new javax.swing.Timer(420, e -> {
            paso[0]++;
            if (paso[0] >= 10) {
                ((javax.swing.Timer) e.getSource()).stop();
                icono.setImage(pintar(TrayManager.pendientes, false));
                return;
            }
            icono.setImage(pintar(TrayManager.pendientes, paso[0] % 2 == 0));
        });
        destello.start();
    }

    public static synchronized void remove() {
        if (destello != null) {
            destello.stop();
            destello = null;
        }
        if (icono != null) {
            SystemTray.getSystemTray().remove(icono);
            icono = null;
        }
    }

    /** Un dibujo por escala de Windows (100 % a 300 %): reducir uno grande dejaba el logo borroso. */
    private static Image pintar(int cantidad, boolean urgente) {
        return new BaseMultiResolutionImage(IntStream.of(16, 20, 24, 28, 32, 40, 48)
                .mapToObj(lado -> pintar(lado, cantidad, urgente)).toArray(Image[]::new));
    }

    private static Image pintar(int lado, int cantidad, boolean urgente) {
        BufferedImage img = new BufferedImage(lado, lado, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Color rojo = new Color(0xE8, 0x2A, 0x2A);

        if (urgente) {
            g.setColor(rojo);
            g.fillRoundRect(0, 0, lado, lado, lado / 3, lado / 3);
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, lado * 3 / 4));
            var fm = g.getFontMetrics();
            g.drawString("!", (lado - fm.stringWidth("!")) / 2, (lado - fm.getHeight()) / 2 + fm.getAscent());
        } else {
            Marca.pintar(g, 0, 0, lado);
            if (cantidad > 0) {
                // Solo un punto: a 16 px un numero no se lee y taparia el logo. La cuenta va en el panel.
                int d = Math.round(lado * 0.32f);
                int borde = Math.max(1, lado / 16);
                g.setComposite(AlphaComposite.Clear);
                g.fillOval(lado - d - borde, lado - d - borde, d + 2 * borde, d + 2 * borde);
                g.setComposite(AlphaComposite.SrcOver);
                g.setColor(rojo);
                g.fillOval(lado - d, lado - d, d, d);
            }
        }
        g.dispose();
        return img;
    }
}
