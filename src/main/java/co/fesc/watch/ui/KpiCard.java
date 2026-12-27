package co.fesc.watch.ui;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.border.EmptyBorder;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/** Tarjeta de indicador: etiqueta arriba, número grande en color. Al pulsarla abre su lista. */
public final class KpiCard extends JButton {

    public KpiCard(String valor, String etiqueta, Color color, Runnable alAbrir) {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(new EmptyBorder(11, 16, 10, 16));
        setPreferredSize(new Dimension(0, 76));
        setContentAreaFilled(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("Ver la lista");
        addActionListener(e -> alAbrir.run());

        JLabel texto = new JLabel(etiqueta);
        texto.setFont(texto.getFont().deriveFont(Font.PLAIN, 12f));
        texto.setForeground(Theme.textMuted());
        texto.setAlignmentX(LEFT_ALIGNMENT);

        JLabel numero = new JLabel(valor);
        numero.setFont(numero.getFont().deriveFont(Font.BOLD, 26f));
        numero.setForeground("0".equals(valor) ? Theme.textMuted() : color);
        numero.setAlignmentX(LEFT_ALIGNMENT);

        add(texto);
        add(Box.createVerticalStrut(2));
        add(numero);
        add(Box.createVerticalGlue());
        getAccessibleContext().setAccessibleName(etiqueta + ": " + valor);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(getModel().isRollover() ? Theme.hover() : Theme.cardBackground());
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
        g2.setColor(isFocusOwner() ? Theme.ACENTO : Theme.borde());
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
        g2.dispose();
    }
}
