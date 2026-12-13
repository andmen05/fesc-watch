package co.fesc.watch.ui;

import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/** Fila del sidebar: icono, texto y contador; hover, activo y foco visibles. */
public final class SidebarItem extends JPanel {

    private static final int ALTO = 38;

    private final JLabel texto = new JLabel();
    private final JLabel contador = new JLabel();
    private final Runnable accion;
    private boolean activo;
    private boolean encima;

    /** icono o punto: pasa uno de los dos (punto != null pinta un círculo de ese color). */
    public SidebarItem(Icon icono, Color punto, String etiqueta, Runnable accion) {
        this.accion = accion;
        setLayout(new BorderLayout(10, 0));
        setOpaque(false);
        setBorder(new EmptyBorder(0, 14, 0, 12));
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(etiqueta);
        getAccessibleContext().setAccessibleName(etiqueta);

        JLabel izquierda = new JLabel(icono);
        if (punto != null) {
            izquierda.setText("●");
            izquierda.setFont(izquierda.getFont().deriveFont(11f));
            izquierda.setForeground(punto);
        }
        izquierda.setPreferredSize(new Dimension(20, ALTO));
        texto.setText(etiqueta);
        texto.setFont(texto.getFont().deriveFont(13f));
        contador.setFont(contador.getFont().deriveFont(Font.BOLD, 11f));

        add(izquierda, BorderLayout.WEST);
        add(texto, BorderLayout.CENTER);
        add(contador, BorderLayout.EAST);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                requestFocusInWindow();
                accion.run();
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                encima = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                encima = false;
                repaint();
            }
        });
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_ENTER, KeyEvent.VK_SPACE -> accion.run();
                    case KeyEvent.VK_DOWN -> transferFocus();
                    case KeyEvent.VK_UP -> transferFocusBackward();
                    default -> {
                        return;
                    }
                }
                e.consume();
            }
        });
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                scrollRectToVisible(new java.awt.Rectangle(getSize()));
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
    }

    public void contador(int valor) {
        contador.setText(valor > 0 ? String.valueOf(valor) : "");
    }

    public void activo(boolean valor) {
        activo = valor;
        texto.setFont(texto.getFont().deriveFont(valor ? Font.BOLD : Font.PLAIN));
        repaint();
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, ALTO);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(super.getPreferredSize().width, ALTO);
    }

    @Override
    protected void paintComponent(Graphics g) {
        texto.setForeground(activo ? Theme.texto() : Theme.textMuted());
        contador.setForeground(activo ? Theme.ACENTO : Theme.textMuted());
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (activo || encima) {
            g2.setColor(Theme.hover());
            g2.fillRoundRect(0, 1, getWidth(), getHeight() - 2, 10, 10);
        }
        if (activo) {
            g2.setColor(Theme.ACENTO);
            g2.fillRoundRect(0, 8, 3, getHeight() - 16, 3, 3);
        }
        if (isFocusOwner()) {
            g2.setColor(Theme.ACENTO);
            g2.drawRoundRect(0, 1, getWidth() - 1, getHeight() - 3, 10, 10);
        }
        g2.dispose();
        super.paintComponent(g);
    }
}
