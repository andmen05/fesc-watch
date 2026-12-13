package co.fesc.watch.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/** Mes en cuadrícula. Los días con entregas van en negrita y color; clic filtra ese día (otro clic lo quita). */
public final class MiniCalendario extends RoundedPanel {

    private static final Locale ES = Locale.forLanguageTag("es-CO");

    private final Consumer<LocalDate> alElegir;
    private final JLabel titulo = new JLabel("", SwingConstants.CENTER);
    private final JPanel dias = new JPanel(new GridLayout(0, 7, 2, 2));
    private YearMonth mes = YearMonth.now(co.fesc.watch.core.Fechas.ZONA);
    private Set<LocalDate> conEntregas = Set.of();
    private LocalDate seleccionado;

    public MiniCalendario(Consumer<LocalDate> alElegir) {
        this.alElegir = alElegir;
        arco(14);
        setLayout(new BorderLayout(0, 6));
        setBorder(new EmptyBorder(10, 10, 10, 10));

        JButton antes = flecha("‹", "Mes anterior", -1);
        JButton despues = flecha("›", "Mes siguiente", 1);
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 12f));
        JPanel cabecera = new JPanel(new BorderLayout());
        cabecera.setOpaque(false);
        cabecera.add(antes, BorderLayout.WEST);
        cabecera.add(titulo, BorderLayout.CENTER);
        cabecera.add(despues, BorderLayout.EAST);

        dias.setOpaque(false);
        add(cabecera, BorderLayout.NORTH);
        add(dias, BorderLayout.CENTER);
        setPreferredSize(new Dimension(250, 230));
        pintar();
    }

    public void datos(Set<LocalDate> conEntregas, LocalDate seleccionado) {
        this.conEntregas = conEntregas;
        this.seleccionado = seleccionado;
        pintar();
    }

    private JButton flecha(String texto, String nombre, int delta) {
        JButton b = new JButton(texto);
        b.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        b.setContentAreaFilled(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setToolTipText(nombre);
        b.getAccessibleContext().setAccessibleName(nombre);
        b.addActionListener(e -> {
            mes = mes.plusMonths(delta);
            pintar();
        });
        return b;
    }

    private void pintar() {
        String nombreMes = mes.getMonth().getDisplayName(TextStyle.FULL, ES);
        titulo.setText(Character.toUpperCase(nombreMes.charAt(0)) + nombreMes.substring(1) + " " + mes.getYear());
        titulo.setForeground(Theme.texto());
        dias.removeAll();
        for (String d : new String[]{"L", "M", "X", "J", "V", "S", "D"}) {
            JLabel l = new JLabel(d, SwingConstants.CENTER);
            l.setFont(l.getFont().deriveFont(Font.BOLD, 9.5f));
            l.setForeground(Theme.textMuted());
            dias.add(l);
        }
        int hueco = mes.atDay(1).getDayOfWeek().getValue() - 1;
        for (int i = 0; i < hueco; i++) {
            dias.add(new JLabel());
        }
        LocalDate hoy = LocalDate.now(co.fesc.watch.core.Fechas.ZONA);
        for (int d = 1; d <= mes.lengthOfMonth(); d++) {
            LocalDate fecha = mes.atDay(d);
            boolean marca = conEntregas.contains(fecha);
            boolean activo = fecha.equals(seleccionado);
            JButton b = new JButton(String.valueOf(d));
            b.setMargin(new java.awt.Insets(0, 0, 0, 0));
            b.setFocusPainted(true);
            b.setBorderPainted(activo || fecha.equals(hoy));
            b.setContentAreaFilled(activo);
            b.setFont(b.getFont().deriveFont(marca ? Font.BOLD : Font.PLAIN, 11f));
            b.setForeground(marca ? Theme.ACENTO : Theme.texto());
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.getAccessibleContext().setAccessibleName(fecha + (marca ? ", con entregas" : ""));
            b.addActionListener(e -> alElegir.accept(activo ? null : fecha));
            dias.add(b);
        }
        dias.revalidate();
        dias.repaint();
    }
}
