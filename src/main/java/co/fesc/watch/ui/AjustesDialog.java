package co.fesc.watch.ui;

import co.fesc.watch.core.AppData;
import co.fesc.watch.core.Arranque;
import co.fesc.watch.core.StateStore;
import co.fesc.watch.notify.Telegram;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.KeyEvent;

/** Ajustes: tema, silencio nocturno, carpeta de datos y versión. */
public final class AjustesDialog extends JDialog {

    public AjustesDialog(Window dueno, StateStore estado, Runnable cambiarTema, Runnable cerrarSesion,
                         Runnable alVincular) {
        super(dueno, "Ajustes", ModalityType.APPLICATION_MODAL);

        JPanel cuerpo = new JPanel();
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setBorder(new EmptyBorder(18, 20, 10, 20));

        cuerpo.add(titulo("Apariencia"));
        JCheckBox oscuro = new JCheckBox("Modo oscuro", Theme.isDark());
        oscuro.addActionListener(e -> {
            cambiarTema.run();
            SwingUtilities.updateComponentTreeUI(this);
        });
        cuerpo.add(fila(oscuro));

        cuerpo.add(Box.createVerticalStrut(14));
        cuerpo.add(titulo("Avisos"));
        JCheckBox silencio = new JCheckBox("Silencio nocturno (23:00 – 07:00)", estado.silencioNocturno());
        silencio.setToolTipText("De noche solo suenan los avisos urgentes");
        silencio.addActionListener(e -> {
            estado.silencioNocturno(silencio.isSelected());
            estado.save();
        });
        cuerpo.add(fila(silencio));
        JCheckBox conWindows = new JCheckBox("Abrir al encender el PC, sin mostrar la ventana", Arranque.activo());
        conWindows.setEnabled(Arranque.disponible());
        conWindows.setToolTipText(Arranque.disponible() ? "Así los avisos llegan sin tener que abrirla"
                : "Disponible en la versión instalada");
        conWindows.addActionListener(e -> {
            boolean activar = conWindows.isSelected();
            conWindows.setEnabled(false);
            new SwingWorker<Void, Void>() {
                @Override
                protected Void doInBackground() throws Exception {
                    Arranque.cambiar(activar);
                    return null;
                }

                @Override
                protected void done() {
                    try {
                        get();
                    } catch (Exception ex) {
                        Throwable causa = ex.getCause() != null ? ex.getCause() : ex;
                        JOptionPane.showMessageDialog(AjustesDialog.this, causa.getMessage(),
                                "Ajustes", JOptionPane.WARNING_MESSAGE);
                    }
                    conWindows.setSelected(Arranque.activo());
                    conWindows.setEnabled(true);
                }
            }.execute();
        });
        cuerpo.add(fila(conWindows));

        cuerpo.add(Box.createVerticalStrut(14));
        cuerpo.add(titulo("Telegram"));
        JLabel estadoTg = new JLabel();
        estadoTg.setFont(estadoTg.getFont().deriveFont(11.5f));
        JButton tg = new JButton();
        Runnable pintarTg = () -> {
            boolean on = Telegram.activo();
            estadoTg.setText(!Telegram.disponible() ? "Esta versión no trae el bot configurado"
                    : on ? "Vinculado: te recuerda las entregas con el PC apagado" : "Sin vincular");
            tg.setText(on ? "Desvincular" : "Vincular con código…");
            tg.setEnabled(Telegram.disponible());
        };
        pintarTg.run();
        tg.addActionListener(e -> {
            boolean desvincular = Telegram.activo();
            String codigo = desvincular ? null : JOptionPane.showInputDialog(this,
                    "1. En Telegram abre @" + Telegram.USUARIO_BOT + " y envíale /start.\n"
                            + "2. Escribe aquí el código que te responde.\n\n"
                            + "El bot guardará tus entregas pendientes (materia, título, enlace y fecha).\n"
                            + "También te reenvía los avisos de la app, sin guardarlos.\n"
                            + "Tu usuario y contraseña del aula no salen de este equipo.\n\nCódigo:",
                    "Vincular Telegram", JOptionPane.PLAIN_MESSAGE);
            if (!desvincular && (codigo == null || codigo.isBlank())) {
                return;
            }
            tg.setEnabled(false);
            new SwingWorker<String, Void>() {
                @Override
                protected String doInBackground() throws Exception {
                    if (desvincular) {
                        Telegram.desvincular();
                        return null;
                    }
                    return Telegram.vincular(codigo);
                }

                @Override
                protected void done() {
                    try {
                        String quien = get();
                        if (quien != null) {
                            alVincular.run();
                            JOptionPane.showMessageDialog(AjustesDialog.this, "Listo, vinculado con " + quien + ".",
                                    "Telegram", JOptionPane.INFORMATION_MESSAGE);
                        }
                    } catch (Exception ex) {
                        Throwable causa = ex.getCause() != null ? ex.getCause() : ex;
                        JOptionPane.showMessageDialog(AjustesDialog.this, causa.getMessage(),
                                "Telegram", JOptionPane.WARNING_MESSAGE);
                    }
                    pintarTg.run();
                    pack();
                }
            }.execute();
        });
        cuerpo.add(fila(estadoTg));
        cuerpo.add(Box.createVerticalStrut(6));
        cuerpo.add(fila(tg));

        cuerpo.add(Box.createVerticalStrut(14));
        cuerpo.add(titulo("Datos"));
        JButton carpeta = new JButton("Abrir carpeta de datos");
        carpeta.setToolTipText(AppData.dir().toString());
        carpeta.addActionListener(e -> {
            try {
                Desktop.getDesktop().open(AppData.dir().toFile());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "No pude abrir " + AppData.dir() + "\n" + ex.getMessage(),
                        "Ajustes", JOptionPane.WARNING_MESSAGE);
            }
        });
        cuerpo.add(fila(carpeta));

        cuerpo.add(Box.createVerticalStrut(14));
        cuerpo.add(titulo("Cuenta"));
        JButton salir = new JButton("Cerrar sesión");
        salir.setToolTipText("Borra tu sesión guardada en este equipo y vuelve a pedir usuario y contraseña");
        salir.addActionListener(e -> {
            int r = JOptionPane.showConfirmDialog(this,
                    "Se borrarán tu sesión y los datos guardados en este equipo.\n¿Cerrar sesión?",
                    "Cerrar sesión", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (r == JOptionPane.YES_OPTION) {
                dispose();
                cerrarSesion.run();
            }
        });
        cuerpo.add(fila(salir));

        String version = AjustesDialog.class.getPackage().getImplementationVersion();
        JLabel acerca = new JLabel("FESC Watch " + (version != null ? version : "1.1.0"));
        acerca.setForeground(Theme.textMuted());
        acerca.setFont(acerca.getFont().deriveFont(11f));
        cuerpo.add(Box.createVerticalStrut(18));
        cuerpo.add(fila(acerca));

        JButton cerrar = new JButton("Cerrar");
        cerrar.addActionListener(e -> dispose());
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pie.setBorder(new EmptyBorder(0, 12, 10, 12));
        pie.add(cerrar);

        getRootPane().setDefaultButton(cerrar);
        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);

        add(cuerpo, BorderLayout.CENTER);
        add(pie, BorderLayout.SOUTH);
        pack();
        setResizable(false);
        setLocationRelativeTo(dueno);
    }

    private static JLabel titulo(String texto) {
        JLabel l = new JLabel(texto.toUpperCase());
        l.setFont(l.getFont().deriveFont(Font.BOLD, 10f));
        l.setForeground(Theme.textMuted());
        l.setBorder(new EmptyBorder(0, 0, 6, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private static JComponent fila(JComponent c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }
}
