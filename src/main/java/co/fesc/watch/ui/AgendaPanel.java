package co.fesc.watch.ui;

import co.fesc.watch.core.CalendarioAcademico;
import co.fesc.watch.core.Fechas;
import co.fesc.watch.core.model.EventoAcademico;
import co.fesc.watch.core.model.Item;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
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

/** Agenda de los proximos 30 dias: entregas del aula y fechas oficiales. */
public final class AgendaPanel extends JPanel {

    private static final int DIAS = 30;
    private static final DateTimeFormatter CABECERA =
            DateTimeFormatter.ofPattern("EEEE d MMM", Locale.forLanguageTag("es-CO"));

    private record Linea(LocalDate dia, long orden, String hora, String titulo, String sub,
                         Color color, Item item) {
    }

    public AgendaPanel(List<Item> items, CalendarioAcademico calendario,
                       LongFunction<Color> colorDe, Consumer<Item> alAbrir, long now) {
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setAlignmentX(Component.LEFT_ALIGNMENT);
        setBorder(new EmptyBorder(4, 2, 24, 6));

        LocalDate hoy = Fechas.zdt(now).toLocalDate();
        LocalDate limite = hoy.plusDays(DIAS - 1);
        List<Linea> lineas = new ArrayList<>();

        for (Item item : items) {
            if (!item.hasDue()) {
                continue;
            }
            LocalDate dia = Fechas.zdt(item.due()).toLocalDate();
            if (dia.isBefore(hoy) || dia.isAfter(limite)) {
                continue;
            }
            String sub = item.courseName() == null ? "" : item.courseName();
            lineas.add(new Linea(dia, item.due(), Fechas.hora(item.due()), item.title(), sub,
                    colorDe.apply(item.courseId()), item));
        }

        for (EventoAcademico evento : calendario.eventos()) {
            if (evento.terminado(hoy)) {
                continue;
            }
            LocalDate dia;
            if (evento.enCurso(hoy)) {
                dia = hoy;
            } else {
                dia = evento.desde();
            }
            if (dia.isBefore(hoy) || dia.isAfter(limite)) {
                continue;
            }
            String sub = evento.categoria().label();
            if (evento.esRango()) {
                sub = sub + "  \u00B7  " + evento.rangoBonito();
            }
            lineas.add(new Linea(dia, dia.atStartOfDay(Fechas.ZONA).toEpochSecond(),
                    "Todo el día", evento.titulo(), sub,
                    FechasPanel.color(evento.categoria()), null));
        }

        lineas.sort(Comparator.comparing(Linea::dia).thenComparingLong(Linea::orden));

        if (lineas.isEmpty()) {
            JLabel vacio = new JLabel("Nada en los próximos " + DIAS + " días.");
            vacio.setForeground(Theme.textMuted());
            vacio.setAlignmentX(Component.LEFT_ALIGNMENT);
            add(vacio);
            return;
        }

        LocalDate diaActual = null;
        for (Linea linea : lineas) {
            if (!linea.dia().equals(diaActual)) {
                diaActual = linea.dia();
                add(cabecera(diaActual, hoy));
            }
            add(fila(linea, alAbrir));
            add(Box.createVerticalStrut(6));
        }
    }

    private JComponent cabecera(LocalDate dia, LocalDate hoy) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.setBorder(new EmptyBorder(10, 4, 6, 0));

        String texto = dia.format(CABECERA).toUpperCase(Locale.ROOT);
        JLabel etiqueta = new JLabel(texto);
        etiqueta.setFont(etiqueta.getFont().deriveFont(Font.BOLD, 11f));
        etiqueta.setForeground(dia.equals(hoy) ? Theme.ACENTO : Theme.textMuted());

        if (dia.equals(hoy)) {
            JLabel hoyChip = new Chip("HOY", new Color(Theme.ACENTO.getRed(), Theme.ACENTO.getGreen(),
                    Theme.ACENTO.getBlue(), 36), Theme.ACENTO);
            JPanel derecha = new JPanel();
            derecha.setOpaque(false);
            derecha.add(hoyChip);
            panel.add(derecha, BorderLayout.EAST);
        }

        panel.add(etiqueta, BorderLayout.WEST);
        compacto(panel);
        return panel;
    }

    private JComponent fila(Linea linea, Consumer<Item> alAbrir) {
        FilaColor fila = new FilaColor(linea.color(), 12, false);
        fila.setLayout(new BorderLayout(12, 0));
        fila.setBorder(new EmptyBorder(9, 16, 9, 14));
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel hora = new JLabel(linea.hora());
        hora.setFont(hora.getFont().deriveFont(Font.BOLD, 10.5f));
        hora.setForeground(linea.color());
        hora.setPreferredSize(new Dimension(86, 18));

        JPanel centro = new JPanel();
        centro.setOpaque(false);
        centro.setLayout(new BoxLayout(centro, BoxLayout.Y_AXIS));

        JLabel titulo = new JLabel("<html><body style='width:420px'>" + escapar(linea.titulo()) + "</body></html>");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 12.5f));
        titulo.setAlignmentX(LEFT_ALIGNMENT);

        JLabel sub = new JLabel(linea.sub());
        sub.setFont(sub.getFont().deriveFont(Font.PLAIN, 11f));
        sub.setForeground(Theme.textMuted());
        sub.setAlignmentX(LEFT_ALIGNMENT);

        centro.add(titulo);
        centro.add(Box.createVerticalStrut(2));
        centro.add(sub);

        fila.add(hora, BorderLayout.WEST);
        fila.add(centro, BorderLayout.CENTER);

        if (linea.item() != null) {
            fila.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            fila.setToolTipText("Abrir en el aula");
            fila.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    alAbrir.accept(linea.item());
                }
            });
        }

        compacto(fila);
        return fila;
    }

    private static void compacto(JComponent componente) {
        componente.setAlignmentX(Component.LEFT_ALIGNMENT);
        Dimension tam = componente.getPreferredSize();
        componente.setMaximumSize(new Dimension(Integer.MAX_VALUE, tam.height));
    }

    private static String escapar(String valor) {
        if (valor == null) {
            return "";
        }
        return valor.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

}
