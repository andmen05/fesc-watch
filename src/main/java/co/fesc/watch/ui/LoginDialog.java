package co.fesc.watch.ui;

import co.fesc.watch.core.AppService;
import co.fesc.watch.core.MoodleException;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Window;
import java.io.IOException;

/** Pantalla de acceso al Aula Virtual. */
public final class LoginDialog extends JDialog {

    private final AppService app;
    private final JTextField usuario = new JTextField();
    private final JPasswordField clave = new JPasswordField();
    private final JLabel mensaje = new JLabel(" ");
    private final JButton entrar = new JButton("Entrar al aula");
    private boolean exito;

    private LoginDialog(Window owner, AppService app) {
        super(owner, "FESC Watch \u2014 Iniciar sesion", ModalityType.APPLICATION_MODAL);
        this.app = app;

        setIconImages(Marca.ICONOS);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel raiz = new JPanel(new BorderLayout());
        raiz.setBorder(new EmptyBorder(28, 32, 26, 32));
        raiz.setLayout(new BoxLayout(raiz, BoxLayout.Y_AXIS));

        JComponent logo = new Logo();
        logo.setAlignmentX(CENTER_ALIGNMENT);

        JLabel titulo = new JLabel("FESC Watch");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 24f));
        titulo.setAlignmentX(CENTER_ALIGNMENT);

        JLabel sub = new JLabel("Tu resumen de tareas del Aula Virtual");
        sub.setFont(sub.getFont().deriveFont(12f));
        sub.setForeground(Theme.textMuted());
        sub.setAlignmentX(CENTER_ALIGNMENT);

        usuario.putClientProperty("JTextField.placeholderText", "Documento o usuario");
        usuario.putClientProperty("JTextField.leadingIcon", null);
        clave.putClientProperty("JTextField.placeholderText", "Contrasena");
        usuario.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        clave.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        usuario.setAlignmentX(CENTER_ALIGNMENT);
        clave.setAlignmentX(CENTER_ALIGNMENT);

        entrar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        entrar.setAlignmentX(CENTER_ALIGNMENT);
        entrar.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        entrar.putClientProperty("JButton.buttonType", "roundRect");
        entrar.addActionListener(e -> conectar());

        mensaje.setFont(mensaje.getFont().deriveFont(11.5f));
        mensaje.setForeground(Theme.textMuted());
        mensaje.setAlignmentX(CENTER_ALIGNMENT);

        JLabel nota = new JLabel("La contrasena se guarda cifrada en este equipo.");
        nota.setFont(nota.getFont().deriveFont(10.5f));
        nota.setForeground(Theme.textMuted());
        nota.setAlignmentX(CENTER_ALIGNMENT);

        raiz.add(logo);
        raiz.add(Box.createVerticalStrut(12));
        raiz.add(titulo);
        raiz.add(Box.createVerticalStrut(4));
        raiz.add(sub);
        raiz.add(Box.createVerticalStrut(24));
        raiz.add(usuario);
        raiz.add(Box.createVerticalStrut(10));
        raiz.add(clave);
        raiz.add(Box.createVerticalStrut(18));
        raiz.add(entrar);
        raiz.add(Box.createVerticalStrut(12));
        raiz.add(mensaje);
        raiz.add(Box.createVerticalStrut(18));
        raiz.add(nota);

        setContentPane(raiz);
        getRootPane().setDefaultButton(entrar);
        clave.addActionListener(e -> conectar());

        setSize(new Dimension(400, 470));
        setLocationRelativeTo(owner);
        setResizable(false);
    }

    public static boolean show(Window owner, AppService app) {
        LoginDialog dialog = new LoginDialog(owner, app);
        dialog.setVisible(true);
        return dialog.exito;
    }

    private void conectar() {
        String user = usuario.getText().trim();
        String pass = new String(clave.getPassword());
        if (user.isEmpty() || pass.isEmpty()) {
            mensaje.setForeground(Theme.ROJO);
            mensaje.setText("Escribe tu usuario y tu contrasena.");
            return;
        }
        entrar.setEnabled(false);
        usuario.setEnabled(false);
        clave.setEnabled(false);
        mensaje.setForeground(Theme.textMuted());
        mensaje.setText("Conectando con el aula\u2026");

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                app.login(user, pass);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    exito = true;
                    dispose();
                } catch (Exception e) {
                    Throwable causa = e.getCause() != null ? e.getCause() : e;
                    mensaje.setForeground(Theme.ROJO);
                    mensaje.setText(explicar(causa));
                    entrar.setEnabled(true);
                    usuario.setEnabled(true);
                    clave.setEnabled(true);
                    clave.selectAll();
                    clave.requestFocusInWindow();
                }
            }
        }.execute();
    }

    private static String explicar(Throwable causa) {
        if (causa instanceof MoodleException me) {
            if (me.code().equals("invalidlogin")) {
                return "Usuario o contrasena incorrectos.";
            }
            if (me.code().equals("servicenotavailable")) {
                return "El aula desactivo el acceso de apps. Avisame para usar el plan B.";
            }
            return me.getMessage();
        }
        if (causa instanceof IOException) {
            return "No pude conectar. Revisa tu internet o el estado del aula.";
        }
        return causa.getMessage() == null ? "Error inesperado." : causa.getMessage();
    }

    /** Logo de la marca. */
    private static final class Logo extends JComponent {
        @Override
        public Dimension getPreferredSize() {
            return new Dimension(56, 56);
        }

        @Override
        public Dimension getMaximumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            Marca.pintar(g2, 0, 0, 56);
            g2.dispose();
        }
    }
}
