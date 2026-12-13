package co.fesc.watch.ui;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.border.EmptyBorder;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;

/** Tarjeta de indicador: etiqueta arriba, número grande en color. */
public final class KpiCard extends RoundedPanel {

    public KpiCard(String valor, String etiqueta, Color color) {
        arco(14);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(new EmptyBorder(11, 16, 10, 16));
        setPreferredSize(new Dimension(0, 76));

        JLabel texto = new JLabel(etiqueta.toUpperCase());
        texto.setFont(texto.getFont().deriveFont(Font.BOLD, 9.5f));
        texto.setForeground(Theme.textMuted());
        texto.setAlignmentX(LEFT_ALIGNMENT);

        JLabel numero = new JLabel(valor);
        numero.setFont(numero.getFont().deriveFont(Font.BOLD, 26f));
        numero.setForeground(color);
        numero.setAlignmentX(LEFT_ALIGNMENT);

        add(texto);
        add(Box.createVerticalStrut(2));
        add(numero);
        add(Box.createVerticalGlue());
        getAccessibleContext().setAccessibleName(etiqueta + ": " + valor);
    }
}
