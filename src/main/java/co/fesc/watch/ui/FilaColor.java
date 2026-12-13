package co.fesc.watch.ui;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/** Tarjeta/fila del sistema visual: fondo redondeado, barra de color de 3 px y hover. */
public class FilaColor extends JPanel {

    private final Color color;
    private final int arco;
    private final boolean alterna;
    private boolean hover;

    public FilaColor(Color color, int arco, boolean alterna) {
        this.color = color;
        this.arco = arco;
        this.alterna = alterna;
        setOpaque(false);
        // Los hijos (botones) roban el mouse: al salir se mira si el puntero sigue dentro.
        MouseAdapter m = new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                marcar(true);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                marcar(getMousePosition(true) != null);
            }
        };
        addMouseListener(m);
    }

    @Override
    public void addNotify() {
        super.addNotify();
        // Propaga el hover desde hijos agregados después del constructor.
        for (var hijo : getComponents()) {
            for (var l : getMouseListeners()) {
                if (!java.util.Arrays.asList(hijo.getMouseListeners()).contains(l)) {
                    hijo.addMouseListener(l);
                }
            }
        }
    }

    private void marcar(boolean valor) {
        if (hover != valor) {
            hover = valor;
            repaint();
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth() - 1;
        int h = getHeight() - 1;
        g2.setColor(hover ? Theme.hover() : alterna ? Theme.cardBackgroundAlt() : Theme.cardBackground());
        g2.fillRoundRect(0, 0, w, h, arco, arco);
        g2.setColor(Theme.borde());
        g2.drawRoundRect(0, 0, w, h, arco, arco);
        g2.setColor(color);
        int inset = Math.max(4, arco / 2);
        g2.fillRoundRect(1, inset, 3, Math.max(1, h - 2 * inset), 3, 3);
        g2.dispose();
        super.paintComponent(g);
    }
}
