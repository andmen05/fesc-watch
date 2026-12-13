package co.fesc.watch.notify;

import co.fesc.watch.ui.RoundedPanel;
import co.fesc.watch.ui.Theme;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JWindow;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.util.ArrayDeque;
import java.util.Deque;

/** Avisos flotantes en la esquina inferior derecha. */
public final class ToastQueue {

    private record Aviso(String kicker, String titulo, String cuerpo, String accion, Runnable alAccionar) {
    }

    private static final Deque<Aviso> COLA = new ArrayDeque<>();
    private static boolean ocupado;

    private ToastQueue() {
    }

    public static void enqueue(String kicker, String titulo, String cuerpo,
                               String accion, Runnable alAccionar) {
        COLA.addLast(new Aviso(kicker, titulo, cuerpo, accion, alAccionar));
        javax.swing.SwingUtilities.invokeLater(ToastQueue::siguiente);
    }

    public static void limpiar() {
        COLA.clear();
    }

    private static void siguiente() {
        if (ocupado || COLA.isEmpty()) {
            return;
        }
        ocupado = true;
        mostrar(COLA.pollFirst());
    }

    private static void mostrar(Aviso aviso) {
        JWindow ventana = new JWindow();
        ventana.setBackground(new Color(0, 0, 0, 0));

        RoundedPanel tarjeta = new RoundedPanel().arco(18);
        tarjeta.setLayout(new BorderLayout(12, 0));
        tarjeta.setBorder(new EmptyBorder(14, 18, 14, 14));

        JPanel textos = new JPanel();
        textos.setOpaque(false);
        textos.setLayout(new BoxLayout(textos, BoxLayout.Y_AXIS));

        if (aviso.kicker != null && !aviso.kicker.isBlank()) {
            JLabel kicker = new JLabel(aviso.kicker.toUpperCase());
            kicker.setFont(kicker.getFont().deriveFont(Font.BOLD, 10f));
            kicker.setForeground(Theme.ACENTO);
            textos.add(kicker);
            textos.add(Box.createVerticalStrut(3));
        }
        JLabel titulo = new JLabel("<html><body style='width:270px'>" + escapar(aviso.titulo) + "</body></html>");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 13.5f));
        textos.add(titulo);

        if (aviso.cuerpo != null && !aviso.cuerpo.isBlank()) {
            JLabel cuerpo = new JLabel("<html><body style='width:270px'>" + escapar(aviso.cuerpo) + "</body></html>");
            cuerpo.setFont(cuerpo.getFont().deriveFont(11.5f));
            cuerpo.setForeground(Theme.textMuted());
            textos.add(Box.createVerticalStrut(3));
            textos.add(cuerpo);
        }

        tarjeta.add(textos, BorderLayout.CENTER);

        if (aviso.accion != null && aviso.alAccionar != null) {
            JButton boton = new JButton(aviso.accion);
            boton.putClientProperty("JButton.buttonType", "roundRect");
            boton.setFocusPainted(false);
            boton.addActionListener(e -> {
                aviso.alAccionar.run();
                ventana.dispose();
                ocupado = false;
                siguiente();
            });
            JPanel este = new JPanel(new BorderLayout());
            este.setOpaque(false);
            este.add(boton, BorderLayout.CENTER);
            tarjeta.add(este, BorderLayout.EAST);
        }

        ventana.setContentPane(tarjeta);
        ventana.pack();
        ventana.setAlwaysOnTop(true);

        Rectangle pantalla = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int ancho = Math.max(ventana.getWidth(), 340);
        int alto = ventana.getHeight();
        int xFinal = pantalla.x + pantalla.width - ancho - 18;
        int yFinal = pantalla.y + pantalla.height - alto - 18;

        ventana.setSize(ancho, alto);
        ventana.setLocation(pantalla.x + pantalla.width, yFinal);
        ventana.setVisible(true);

        animar(ventana, pantalla.x + pantalla.width, xFinal, yFinal, () -> {
            Timer espera = new Timer(9000, e -> animar(ventana, xFinal,
                    pantalla.x + pantalla.width, yFinal, () -> {
                        ventana.dispose();
                        ocupado = false;
                        siguiente();
                    }));
            espera.setRepeats(false);
            espera.start();
        });
    }

    private static void animar(JWindow ventana, int desde, int hasta, int y, Runnable fin) {
        int pasos = 16;
        int[] paso = {0};
        Timer timer = new Timer(12, null);
        timer.addActionListener(e -> {
            paso[0]++;
            double p = Math.min(1.0, paso[0] / (double) pasos);
            double suave = 1 - Math.pow(1 - p, 3);
            ventana.setLocation((int) (desde + (hasta - desde) * suave), y);
            if (paso[0] >= pasos) {
                timer.stop();
                if (fin != null) {
                    fin.run();
                }
            }
        });
        timer.start();
    }

    private static String escapar(String valor) {
        if (valor == null) {
            return "";
        }
        return valor.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
