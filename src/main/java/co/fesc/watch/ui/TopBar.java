package co.fesc.watch.ui;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.util.function.Consumer;

/** Barra superior: saludo, buscador, acciones e indicador de sincronización. */
public final class TopBar extends JPanel {

    /** Acciones de los botones; las que abren popup reciben el botón como ancla. */
    public record Acciones(Runnable calculadora, Runnable compartir, Consumer<JComponent> campana,
                           Consumer<JComponent> ajustes, Runnable tema) {
    }

    /** buscar, refrescar y estado son de MainWindow: sus listeners sobreviven al cambio de tema. */
    public TopBar(String saludo, JTextField buscar, JButton refrescar, JLabel estado, Acciones acciones) {
        setLayout(new BorderLayout(20, 0));
        setOpaque(false);
        setBorder(new EmptyBorder(18, 24, 10, 24));

        JPanel textos = new JPanel();
        textos.setOpaque(false);
        textos.setLayout(new BoxLayout(textos, BoxLayout.Y_AXIS));
        JLabel hola = new JLabel(saludo);
        hola.setFont(hola.getFont().deriveFont(Font.BOLD, 20f));
        JLabel sub = new JLabel("Monitoreo de Aula Virtual FESC");
        sub.setFont(sub.getFont().deriveFont(12f));
        sub.setForeground(Theme.textMuted());
        textos.add(hola);
        textos.add(Box.createVerticalStrut(2));
        textos.add(sub);

        buscar.setPreferredSize(new Dimension(340, 36));
        buscar.putClientProperty("JTextField.placeholderText", "Buscar tareas, cursos o material… (Ctrl + F)");
        buscar.putClientProperty("JTextField.showClearButton", true);
        buscar.putClientProperty("JTextField.leadingIcon", Icons.icon(Icons.BUSCAR, 13f, Theme.textMuted()));
        buscar.getAccessibleContext().setAccessibleName("Buscar");
        JPanel centro = new JPanel(new GridBagLayout());
        centro.setOpaque(false);
        centro.add(buscar);

        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        derecha.setOpaque(false);
        derecha.add(icono(new JButton(), Icons.CALCULADORA,
                "Calculadora de notas (25/25/20/30)", acciones.calculadora()));
        derecha.add(icono(new JButton(), Icons.COMPARTIR,
                "Compartir: genera un .ics para importar las fechas en el celular", acciones.compartir()));
        derecha.add(icono(refrescar, Icons.SINCRONIZAR, "Sincronizar ahora", null));
        JButton campana = icono(new JButton(), Icons.CAMPANA, "Últimos avisos", null);
        campana.addActionListener(e -> acciones.campana().accept(campana));
        derecha.add(campana);
        JButton ajustes = icono(new JButton(), Icons.AJUSTES, "Ajustes", null);
        ajustes.addActionListener(e -> acciones.ajustes().accept(ajustes));
        derecha.add(ajustes);
        derecha.add(icono(new JButton(), Theme.isDark() ? Icons.SOL : Icons.LUNA,
                "Cambiar entre modo claro y oscuro", acciones.tema()));

        JPanel fila = new JPanel(new BorderLayout(20, 0));
        fila.setOpaque(false);
        fila.add(textos, BorderLayout.WEST);
        fila.add(centro, BorderLayout.CENTER);
        fila.add(derecha, BorderLayout.EAST);

        estado.setFont(estado.getFont().deriveFont(11.5f));
        estado.setBorder(new EmptyBorder(10, 0, 0, 0));

        add(fila, BorderLayout.CENTER);
        add(estado, BorderLayout.SOUTH);
    }

    static JButton icono(JButton boton, char glifo, String ayuda, Runnable accion) {
        boton.setText(null);
        boton.setIcon(Icons.icon(glifo, 16f, null));
        boton.setToolTipText(ayuda);
        boton.getAccessibleContext().setAccessibleName(ayuda);
        boton.putClientProperty("JButton.buttonType", "toolBarButton");
        boton.setFocusPainted(false);
        boton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        boton.setPreferredSize(new Dimension(36, 36));
        if (accion != null) {
            boton.addActionListener(e -> accion.run());
        }
        return boton;
    }
}
