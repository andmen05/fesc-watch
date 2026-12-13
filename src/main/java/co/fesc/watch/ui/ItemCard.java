package co.fesc.watch.ui;

import co.fesc.watch.core.Fechas;
import co.fesc.watch.core.model.Item;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;

/** Tarjeta de una tarea / material / cuestionario. */
public final class ItemCard extends FilaColor {

    private final Item item;

    public ItemCard(Item item, Color color, long now, Runnable onOpen) {
        this(item, color, now, onOpen, null);
    }

    public ItemCard(Item item, Color color, long now, Runnable onOpen, Runnable onEntregado) {
        super(color, 14, false);
        this.item = item;

        setLayout(new BorderLayout(14, 0));
        setBorder(new EmptyBorder(12, 18, 12, 14));

        add(center(now), BorderLayout.CENTER);
        add(right(now, onOpen, onEntregado), BorderLayout.EAST);
    }

    public Item item() {
        return item;
    }

    private JPanel center(long now) {
        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        JLabel titulo = new JLabel(item.title()); // texto plano: Swing recorta con "…" si no cabe
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 13.5f));
        titulo.setAlignmentX(LEFT_ALIGNMENT);
        titulo.setToolTipText(item.title());

        StringBuilder sub = new StringBuilder();
        sub.append(item.kind().label());
        if (item.courseName() != null) {
            sub.append("  ·  ").append(item.courseName());
        }
        if (item.section() != null && !item.section().isBlank() && !item.section().equals("general")) {
            sub.append("  ·  ").append(item.section());
        }
        if (item.detail() != null && !item.detail().isBlank()) {
            sub.append("  ·  ").append(item.detail());
        }
        if (item.sizeBytes() > 0) {
            sub.append("  ·  ").append(humanSize(item.sizeBytes()));
        }

        JLabel detalle = new JLabel(sub.toString());
        detalle.setFont(detalle.getFont().deriveFont(11f));
        detalle.setForeground(Theme.textMuted());
        detalle.setAlignmentX(LEFT_ALIGNMENT);

        center.add(titulo);
        center.add(Box.createVerticalStrut(4));
        center.add(detalle);

        if (item.hasDue() || item.isGraded()) {
            String extra;
            if (item.isGraded()) {
                extra = "Nota: " + nota(item.grade());
            } else if (item.isDone()) {
                extra = "Entregado";
            } else {
                extra = (item.due() < now ? "Venci\u00F3 " : "Vence ") + Fechas.fechaHora(item.due());
            }
            JLabel linea = new JLabel(extra);
            linea.setFont(linea.getFont().deriveFont(11f));
            linea.setForeground(Theme.textMuted());
            linea.setAlignmentX(LEFT_ALIGNMENT);
            center.add(Box.createVerticalStrut(3));
            center.add(linea);
        }
        return center;
    }

    /** "45.00000" -> "45"; "4,50" -> "4.5". Solo para mostrar: lo guardado no se toca. */
    static String nota(String valor) {
        try {
            return new java.math.BigDecimal(valor.trim().replace(',', '.'))
                    .stripTrailingZeros().toPlainString();
        } catch (NumberFormatException noNumerica) {
            return valor; // "Aprobado", "A", "45 / 100": se deja como viene
        }
    }

    private JPanel right(long now, Runnable onOpen, Runnable onEntregado) {
        JPanel wrapper = new JPanel(new GridBagLayout());
        wrapper.setOpaque(false);

        JPanel chips = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        chips.setOpaque(false);

        if (item.hasDue() && !item.isDone()) {
            long due = item.due();
            boolean vencida = due < now;
            long horas = (due - now) / 3600;
            Color c = vencida ? Theme.peligro() : horas <= 24 ? Theme.peligro() : horas <= 72 ? Theme.alerta() : Theme.exito();
            String text = vencida ? "Vencida" : Fechas.relativo(due, now);
            chips.add(new Chip(text, new Color(c.getRed(), c.getGreen(), c.getBlue(), 42), c));
        } else if (item.isGraded()) {
            chips.add(new Chip(nota(item.grade()), new Color(Theme.exito().getRed(), Theme.exito().getGreen(),
                    Theme.exito().getBlue(), 42), Theme.exito()));
        } else if (item.isDone()) {
            chips.add(Chip.suave("Entregado", Theme.exito()));
        } else if (item.kind() == Item.Kind.MATERIAL || item.kind() == Item.Kind.FORO) {
            chips.add(Chip.suave("Nuevo", Theme.info()));
        }

        if (item.isPending() && onEntregado != null) {
            JButton entregado = enlace("Ya lo entregué");
            entregado.setToolTipText("Lo subiste por fuera del aula: silenciarlo aquí");
            entregado.addActionListener(e -> onEntregado.run());
            chips.add(entregado);
        }

        if (item.url() != null && !item.url().isBlank()) {
            JButton abrir = new JButton("Abrir");
            abrir.setFocusPainted(false);
            abrir.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            abrir.putClientProperty("JButton.buttonType", "borderless");
            abrir.setForeground(Theme.ACENTO);
            abrir.addActionListener(e -> onOpen.run());
            chips.add(abrir);
        }

        wrapper.add(chips);
        return wrapper;
    }

    private static JButton enlace(String texto) {
        JButton boton = new JButton(texto);
        boton.setFocusPainted(false);
        boton.setContentAreaFilled(false);
        boton.setBorderPainted(false);
        boton.setOpaque(false);
        boton.setForeground(Theme.textMuted());
        boton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        boton.setFont(boton.getFont().deriveFont(Font.PLAIN, 10.5f));
        return boton;
    }

    private static String humanSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return Math.round(bytes / 1024.0) + " KB";
        }
        return String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
