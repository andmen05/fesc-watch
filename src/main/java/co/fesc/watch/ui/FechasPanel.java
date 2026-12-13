package co.fesc.watch.ui;

import co.fesc.watch.core.CalendarioAcademico;
import co.fesc.watch.core.Fechas;
import co.fesc.watch.core.model.EventoAcademico;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Linea de tiempo con las fechas oficiales del calendario academico FESC. */
public final class FechasPanel extends JPanel {

    private static final DateTimeFormatter MES = DateTimeFormatter
            .ofPattern("MMMM yyyy", Locale.forLanguageTag("es-CO"));
    private static final DateTimeFormatter DIA_CORTO = DateTimeFormatter
            .ofPattern("d MMM yyyy", Locale.forLanguageTag("es-CO"));

    public FechasPanel(CalendarioAcademico calendario, long now) {
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setAlignmentX(Component.LEFT_ALIGNMENT);
        setBorder(new EmptyBorder(4, 2, 24, 6));

        LocalDate hoy = Fechas.zdt(now).toLocalDate();

        if (!calendario.vacio()) {
            add(encabezado(calendario, hoy));
            add(Box.createVerticalStrut(6));
        }

        List<EventoAcademico> visibles = new ArrayList<>();
        for (EventoAcademico evento : calendario.eventos()) {
            if (!evento.terminado(hoy)) {
                visibles.add(evento);
            }
        }
        visibles.sort(Comparator.comparing(EventoAcademico::desde)
                .thenComparing(EventoAcademico::hasta));

        if (visibles.isEmpty()) {
            JLabel vacio = new JLabel("No hay fechas oficiales cargadas para este periodo.");
            vacio.setForeground(Theme.textMuted());
            vacio.setAlignmentX(Component.LEFT_ALIGNMENT);
            add(vacio);
            return;
        }

        LocalDate mesActual = null;
        for (EventoAcademico evento : visibles) {
            LocalDate mes = evento.desde().withDayOfMonth(1);
            if (!mes.equals(mesActual)) {
                mesActual = mes;
                add(cabeceraMes(mes));
            }
            add(fila(evento, hoy));
            add(Box.createVerticalStrut(7));
        }
    }

    private JComponent encabezado(CalendarioAcademico calendario, LocalDate hoy) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel titulo = new JLabel("Calendario oficial " + calendario.periodo()
                + "  \u00B7  " + calendario.modalidad());
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 15f));
        titulo.setAlignmentX(Component.LEFT_ALIGNMENT);

        StringBuilder sub = new StringBuilder();
        sub.append(calendario.eventos().size()).append(" fechas cargadas");
        if (calendario.inicio() != null && calendario.fin() != null) {
            sub.append("  \u00B7  periodo del ")
                    .append(calendario.inicio().format(DIA_CORTO))
                    .append(" al ")
                    .append(calendario.fin().format(DIA_CORTO));
        }
        long porVencer = calendario.eventos().stream()
                .filter(e -> !e.terminado(hoy) && e.diasParaInicio(hoy) <= 7)
                .count();
        if (porVencer > 0) {
            sub.append("  \u00B7  ").append(porVencer)
                    .append(porVencer == 1 ? " esta semana" : " en la proxima semana");
        }

        JLabel detalle = new JLabel(sub.toString());
        detalle.setFont(detalle.getFont().deriveFont(Font.PLAIN, 11.5f));
        detalle.setForeground(Theme.textMuted());
        detalle.setAlignmentX(Component.LEFT_ALIGNMENT);

        panel.add(titulo);
        panel.add(Box.createVerticalStrut(3));
        panel.add(detalle);
        panel.setBorder(new EmptyBorder(2, 4, 2, 0));
        compacto(panel);
        return panel;
    }

    private JComponent cabeceraMes(LocalDate mes) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.setBorder(new EmptyBorder(10, 4, 6, 0));

        JLabel texto = new JLabel(mes.format(MES).toUpperCase(Locale.ROOT));
        texto.setFont(texto.getFont().deriveFont(Font.BOLD, 11f));
        texto.setForeground(Theme.textMuted());
        panel.add(texto, BorderLayout.WEST);
        compacto(panel);
        return panel;
    }

    private JComponent fila(EventoAcademico evento, LocalDate hoy) {
        Color color = color(evento.categoria());
        FilaColor fila = new FilaColor(color, 14, false);
        fila.setLayout(new BorderLayout(12, 0));
        fila.setBorder(new EmptyBorder(11, 16, 11, 14));
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel izquierda = new JPanel();
        izquierda.setOpaque(false);
        izquierda.setLayout(new BoxLayout(izquierda, BoxLayout.Y_AXIS));

        JPanel etiquetas = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        etiquetas.setOpaque(false);
        etiquetas.add(new Chip(evento.categoria().label().toUpperCase(Locale.ROOT),
                new Color(color.getRed(), color.getGreen(), color.getBlue(), 36), color));
        etiquetas.setAlignmentX(LEFT_ALIGNMENT);

        JLabel titulo = new JLabel("<html><body style='width:400px'>" + escapar(evento.titulo()) + "</body></html>");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 13.5f));
        titulo.setAlignmentX(LEFT_ALIGNMENT);

        JLabel rango = new JLabel(evento.rangoBonito());
        rango.setFont(rango.getFont().deriveFont(Font.PLAIN, 11.5f));
        rango.setForeground(Theme.textMuted());
        rango.setAlignmentX(LEFT_ALIGNMENT);

        izquierda.add(etiquetas);
        izquierda.add(Box.createVerticalStrut(6));
        izquierda.add(titulo);
        izquierda.add(Box.createVerticalStrut(3));
        izquierda.add(rango);

        if (evento.detalle() != null && !evento.detalle().isBlank()) {
            JLabel detalle = new JLabel("<html><body style='width:400px'>"
                    + escapar(evento.detalle()) + "</body></html>");
            detalle.setFont(detalle.getFont().deriveFont(Font.PLAIN, 11f));
            detalle.setForeground(Theme.textMuted());
            detalle.setAlignmentX(LEFT_ALIGNMENT);
            izquierda.add(Box.createVerticalStrut(3));
            izquierda.add(detalle);
        }

        fila.add(izquierda, BorderLayout.CENTER);
        fila.add(cuenta(evento, hoy, color), BorderLayout.EAST);
        compacto(fila);
        return fila;
    }

    private JComponent cuenta(EventoAcademico evento, LocalDate hoy, Color color) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));

        String texto;
        Color tono;
        if (evento.enCurso(hoy)) {
            long diasFin = evento.diasParaFin(hoy);
            if (diasFin == 0) {
                texto = "último día";
                tono = Theme.peligro();
            } else if (diasFin == 1) {
                texto = "cierra mañana";
                tono = Theme.peligro();
            } else {
                texto = "en curso · " + diasFin + " d";
                tono = Theme.exito();
            }
        } else {
            long dias = evento.diasParaInicio(hoy);
            if (dias <= 0) {
                texto = "hoy";
                tono = Theme.peligro();
            } else if (dias == 1) {
                texto = "mañana";
                tono = Theme.peligro();
            } else {
                texto = "en " + dias + " d";
                tono = dias <= 3 ? Theme.peligro() : dias <= 7 ? Theme.alerta() : Theme.textMuted();
            }
        }

        JLabel chip = new Chip(texto, new Color(tono.getRed(), tono.getGreen(), tono.getBlue(), 34), tono);
        chip.setAlignmentX(Component.RIGHT_ALIGNMENT);
        panel.add(chip);
        return panel;
    }

    public static Color color(EventoAcademico.Categoria categoria) {
        return switch (categoria) {
            case MATRICULA -> Theme.peligro();
            case EVALUACION -> Theme.alerta();
            case TRAMITE -> Theme.info();
            case PERIODO -> Theme.TEAL;
            case INSTITUCIONAL -> Theme.MORADO;
        };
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
