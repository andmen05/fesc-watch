package co.fesc.watch.ui;

import co.fesc.watch.core.Fechas;
import co.fesc.watch.core.model.Item;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Scrollable;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.LongFunction;

/** Calendario de los proximos 7 dias, una columna por dia. */
public final class SemanaPanel extends JPanel implements Scrollable {

    private static final DateTimeFormatter SOLO_DIA =
            DateTimeFormatter.ofPattern("EEE", Locale.forLanguageTag("es-CO"));
    private static final DateTimeFormatter NUMERO_DIA =
            DateTimeFormatter.ofPattern("d", Locale.forLanguageTag("es-CO"));

    private static final int MAXIMO_POR_DIA = 9;

    public SemanaPanel(List<Item> items, LongFunction<Color> colorDe, Consumer<Item> alAbrir) {
        setOpaque(false);
        setLayout(new GridLayout(1, 7, 6, 0));
        setBorder(new EmptyBorder(2, 0, 0, 0));

        LocalDate hoy = Fechas.zdt(System.currentTimeMillis() / 1000).toLocalDate();

        for (int i = 0; i < 7; i++) {
            LocalDate dia = hoy.plusDays(i);
            List<Item> delDia = new ArrayList<>();
            for (Item item : items) {
                if (!item.hasDue()) {
                    continue;
                }
                if (Fechas.zdt(item.due()).toLocalDate().equals(dia)) {
                    delDia.add(item);
                }
            }
            delDia.sort(Comparator.comparingLong(Item::due));
            add(columna(dia, i == 0, delDia, colorDe, alAbrir));
        }
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, 480);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(super.getPreferredSize().width, 480);
    }

    // Las 7 columnas se reparten el ancho visible: nunca aparece scroll horizontal.
    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientacion, int direccion) {
        return 24;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientacion, int direccion) {
        return 120;
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }

    private JPanel columna(LocalDate dia, boolean esHoy, List<Item> delDia,
                           LongFunction<Color> colorDe, Consumer<Item> alAbrir) {
        RoundedPanel columna = new RoundedPanel().arco(12);
        columna.setLayout(new BorderLayout(0, 6));
        columna.setBorder(new EmptyBorder(10, 6, 10, 6));

        columna.add(cabecera(dia, esHoy, delDia.size()), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel();
        cuerpo.setOpaque(false);
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));

        if (delDia.isEmpty()) {
            JLabel vacio = new JLabel("libre");
            vacio.setFont(vacio.getFont().deriveFont(Font.PLAIN, 10.5f));
            vacio.setForeground(Theme.textMuted());
            vacio.setAlignmentX(LEFT_ALIGNMENT);
            compacto(vacio);
            cuerpo.add(Box.createVerticalStrut(4));
            cuerpo.add(vacio);
        } else {
            int mostrados = Math.min(delDia.size(), MAXIMO_POR_DIA);
            for (int i = 0; i < mostrados; i++) {
                Item item = delDia.get(i);
                JPanel fila = fila(item, colorDe.apply(item.courseId()), alAbrir);
                compacto(fila);
                cuerpo.add(fila);
                cuerpo.add(Box.createVerticalStrut(5));
            }
            if (delDia.size() > mostrados) {
                JLabel mas = new JLabel("+" + (delDia.size() - mostrados) + " mas");
                mas.setFont(mas.getFont().deriveFont(Font.PLAIN, 10f));
                mas.setForeground(Theme.textMuted());
                mas.setAlignmentX(LEFT_ALIGNMENT);
                compacto(mas);
                cuerpo.add(mas);
            }
        }

        columna.add(cuerpo, BorderLayout.CENTER);
        return columna;
    }

    private JPanel cabecera(LocalDate dia, boolean esHoy, int cantidad) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);

        String etiqueta = dia.format(SOLO_DIA).toUpperCase(Locale.ROOT)
                + (cantidad > 0 ? " \u00B7 " + cantidad : "");
        JLabel nombre = new JLabel(etiqueta);
        nombre.setFont(nombre.getFont().deriveFont(Font.BOLD, 10f));
        nombre.setForeground(esHoy ? Theme.ACENTO : Theme.textMuted());

        JLabel numero = new JLabel(esHoy ? "HOY" : dia.format(NUMERO_DIA));
        numero.setFont(numero.getFont().deriveFont(Font.BOLD, esHoy ? 12f : 15f));
        if (esHoy) {
            numero.setForeground(Theme.ACENTO);
        }

        panel.add(nombre, BorderLayout.WEST);
        panel.add(numero, BorderLayout.EAST);
        return panel;
    }

    private JPanel fila(Item item, Color color, Consumer<Item> alAbrir) {
        FilaColor fila = new FilaColor(color, 8, true);
        fila.setLayout(new BorderLayout(0, 1));
        fila.setBorder(new EmptyBorder(3, 8, 3, 3));
        fila.setToolTipText("<html>" + escape(item.title())
                + "<br><i>" + escape(item.courseName() == null ? "" : item.courseName()) + "</i></html>");

        JLabel hora = new JLabel(Fechas.hora(item.due()));
        hora.setFont(hora.getFont().deriveFont(Font.BOLD, 9.5f));
        hora.setForeground(color);

        JLabel titulo = new JLabel("<html><body style='width:72px'>" + escape(item.title()) + "</body></html>");
        titulo.setFont(titulo.getFont().deriveFont(10.5f));

        fila.add(hora, BorderLayout.NORTH);
        fila.add(titulo, BorderLayout.CENTER);

        fila.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        fila.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                alAbrir.accept(item);
            }
        });
        return fila;
    }

    /** Impide que BoxLayout estire en vertical un componente mas de lo que mide. */
    private static void compacto(JComponent componente) {
        componente.setAlignmentX(LEFT_ALIGNMENT);
        Dimension tam = componente.getPreferredSize();
        componente.setMaximumSize(new Dimension(Integer.MAX_VALUE, tam.height));
    }


    private static String escape(String valor) {
        if (valor == null) {
            return "";
        }
        return valor.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
