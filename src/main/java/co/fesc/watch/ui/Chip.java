package co.fesc.watch.ui;

import javax.swing.JLabel;
import javax.swing.border.EmptyBorder;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/** Etiqueta con fondo redondeado y color propio (badges de estado). */
public final class Chip extends JLabel {

    private final Color fondo;
    private final Color texto;

    public Chip(String label, Color fondo, Color texto) {
        super(label);
        this.fondo = fondo;
        this.texto = texto;
        setForeground(texto);
        setOpaque(false);
        setBorder(new EmptyBorder(2, 8, 2, 8));
        setFont(getFont().deriveFont(java.awt.Font.BOLD, 10.5f));
    }

    public static Chip suave(String label, Color base) {
        Color bg = new Color(base.getRed(), base.getGreen(), base.getBlue(), 38);
        return new Chip(label, bg, base);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(fondo);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
        g2.dispose();
        super.paintComponent(g);
    }

    @Override
    public Color getForeground() {
        return texto;
    }
}
