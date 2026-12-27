package co.fesc.watch.ui;

import co.fesc.watch.core.Arranque;
import co.fesc.watch.notify.Telegram;
import co.fesc.watch.notify.ToastQueue;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Window;
import java.net.URI;
import java.util.concurrent.Callable;

/** Primera vez: para qué sirve la app, cómo avisa y Telegram. Todo se puede saltar. */
public final class BienvenidaDialog extends JDialog {

    private static final int PASOS = 3;

    private final CardLayout cartas = new CardLayout();
    private final JPanel paginas = new JPanel(cartas);
    private final JLabel progreso = new JLabel();
    private final JButton atras = boton("Atrás");
    private final JButton siguiente = boton("Siguiente");
    private final String textoFinal;
    private int paso;

    private BienvenidaDialog(Window dueno, String textoFinal) {
        super(dueno, "Bienvenida a FESC Watch", ModalityType.APPLICATION_MODAL);
        this.textoFinal = textoFinal;
        setIconImages(Marca.ICONOS);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        paginas.add(queHace(), "0");
        paginas.add(avisos(), "1");
        paginas.add(telegram(), "2");

        progreso.setForeground(Theme.textMuted());
        atras.addActionListener(e -> ir(paso - 1));
        siguiente.addActionListener(e -> {
            if (paso == PASOS - 1) {
                dispose();
            } else {
                ir(paso + 1);
            }
        });
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        botones.add(atras);
        botones.add(siguiente);
        JPanel pie = new JPanel(new BorderLayout());
        pie.add(progreso, BorderLayout.WEST);
        pie.add(botones, BorderLayout.EAST);

        JPanel raiz = new JPanel(new BorderLayout(0, 16));
        raiz.setBorder(new EmptyBorder(26, 32, 20, 32));
        raiz.add(paginas, BorderLayout.CENTER);
        raiz.add(pie, BorderLayout.SOUTH);
        setContentPane(raiz);
        getRootPane().setDefaultButton(siguiente);
        ir(0);
        setSize(new Dimension(540, 500));
        setResizable(false);
        setLocationRelativeTo(dueno);
    }

    /** textoFinal: lo que dice el último botón, según lo que venga después. */
    public static void show(Window dueno, String textoFinal) {
        new BienvenidaDialog(dueno, textoFinal).setVisible(true);
    }

    private void ir(int nuevo) {
        paso = nuevo;
        cartas.show(paginas, String.valueOf(paso));
        progreso.setText("Paso " + (paso + 1) + " de " + PASOS);
        atras.setVisible(paso > 0);
        siguiente.setText(paso == PASOS - 1 ? textoFinal : "Siguiente");
    }

    // --------------------------------------------------------------- páginas

    private JComponent queHace() {
        JPanel p = pagina("Que no se te pase ninguna entrega",
                "FESC Watch revisa tu Aula Virtual y te avisa antes de que algo venza.");
        p.add(punto(Icons.TAREAS, "Todo en un solo lugar",
                "Tareas, cuestionarios, material y notas de todos tus cursos."));
        p.add(punto(Icons.CAMPANA, "Avisos a tiempo",
                "48, 24, 6 y 1 hora antes, y cuando hay tarea nueva, cambio de fecha o nota."));
        p.add(punto(Icons.AGENDA, "Fechas oficiales",
                "Matrícula, previos, finales y trámites de la FESC."));
        p.add(Box.createVerticalStrut(6));
        p.add(texto("Solo lee tu aula: no entrega ni cambia nada por ti. Es un proyecto estudiantil, "
                + "no oficial de la FESC.", 11.5f, Theme.textMuted()));
        return p;
    }

    private JComponent avisos() {
        JPanel p = pagina("Los avisos en este PC",
                "Aparecen en la esquina de la pantalla mientras FESC Watch esté abierta.");
        p.add(punto(Icons.INICIO, "Cerrar la ventana no la apaga",
                "Queda junto al reloj. Para apagarla: clic en su icono y luego Salir."));

        JLabel estado = texto("", 12f, Theme.textMuted());
        JButton activar = boton("");
        Runnable pintar = () -> {
            boolean si = Arranque.activo();
            activar.setVisible(Arranque.disponible());
            activar.setText(si ? "No abrir con Windows" : "Abrir al encender el PC");
            escribir(estado, !Arranque.disponible()
                    ? "Abrirla al encender el PC está disponible en la versión instalada."
                    : si ? "✓ Se abre sola al encender el PC, sin mostrar la ventana."
                    : "Recomendado: que se abra sola al encender el PC, sin mostrar la ventana.",
                    si ? Theme.exito() : Theme.textMuted());
        };
        pintar.run();
        activar.addActionListener(e -> trabajar(activar, estado, () -> {
            Arranque.cambiar(!Arranque.activo());
            return null;
        }, pintar));
        JButton probar = boton("Ver un aviso de ejemplo");
        probar.addActionListener(e -> ToastQueue.enqueue("⏰  Curso de ejemplo", "Vence en 6 h",
                "Así te aviso cuando una entrega está cerca.", null, null));

        p.add(Box.createVerticalStrut(8));
        p.add(estado);
        p.add(Box.createVerticalStrut(10));
        p.add(fila(activar, probar));
        return p;
    }

    private JComponent telegram() {
        JPanel p = pagina("¿Y con el PC apagado?",
                "El bot de Telegram te recuerda las entregas en el celular. Es opcional.");
        p.add(punto(Icons.CHECK, "El bot nunca recibe tu contraseña",
                "Solo guarda materia, título, enlace y fecha de lo que tienes pendiente."));

        JLabel estado = texto("", 12f, Theme.textMuted());
        JButton abrir = boton("1. Pedir código en Telegram");
        JTextField codigo = new JTextField(10);
        codigo.putClientProperty("JTextField.placeholderText", "Código");
        codigo.getAccessibleContext().setAccessibleName("Código de Telegram");
        JButton vincular = boton("2. Vincular");
        JPanel controles = fila(abrir, codigo, vincular);
        Runnable pintar = () -> {
            boolean si = Telegram.activo();
            controles.setVisible(!si && Telegram.disponible());
            escribir(estado, si ? "✓ Telegram vinculado. Te llegarán los recordatorios aunque el PC esté apagado."
                    : Telegram.disponible() ? "Abre el bot, toca Iniciar y pega aquí el código que te responde."
                    : "Esta versión no trae el bot configurado.", si ? Theme.exito() : Theme.textMuted());
        };
        pintar.run();
        abrir.addActionListener(e -> {
            try {
                Desktop.getDesktop().browse(URI.create("https://t.me/" + Telegram.USUARIO_BOT + "?start=app"));
            } catch (Exception ex) {
                escribir(estado, "No pude abrir el navegador. Busca @" + Telegram.USUARIO_BOT + " en Telegram.",
                        Theme.peligro());
            }
        });
        Runnable enviar = () -> {
            String valor = codigo.getText().trim();
            if (valor.isEmpty()) {
                escribir(estado, "Pega primero el código que te dio el bot.", Theme.peligro());
                return;
            }
            trabajar(vincular, estado, () -> {
                Telegram.vincular(valor);
                return null;
            }, pintar);
        };
        vincular.addActionListener(e -> enviar.run());
        codigo.addActionListener(e -> enviar.run());

        p.add(Box.createVerticalStrut(8));
        p.add(estado);
        p.add(Box.createVerticalStrut(10));
        p.add(controles);
        p.add(Box.createVerticalStrut(12));
        p.add(texto("También puedes hacerlo después, en Ajustes.", 11.5f, Theme.textMuted()));
        return p;
    }

    /** Hace algo lento fuera del hilo de Swing y muestra el error en la misma página. */
    private static void trabajar(JButton boton, JLabel estado, Callable<Void> tarea, Runnable alTerminar) {
        boton.setEnabled(false);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                return tarea.call();
            }

            @Override
            protected void done() {
                boton.setEnabled(true);
                try {
                    get();
                    alTerminar.run();
                } catch (Exception e) {
                    Throwable causa = e.getCause() != null ? e.getCause() : e;
                    escribir(estado, causa.getMessage() == null ? "No se pudo completar." : causa.getMessage(),
                            Theme.peligro());
                }
            }
        }.execute();
    }

    // ---------------------------------------------------------------- piezas

    private static JPanel pagina(String titulo, String sub) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JComponent logo = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Marca.pintar(g2, 0, 0, 48);
                g2.dispose();
            }
        };
        logo.setPreferredSize(new Dimension(48, 48));
        logo.setMaximumSize(new Dimension(48, 48));
        logo.setAlignmentX(LEFT_ALIGNMENT);
        JLabel t = new JLabel(titulo);
        t.setFont(t.getFont().deriveFont(Font.BOLD, 21f));
        t.setAlignmentX(LEFT_ALIGNMENT);
        p.add(logo);
        p.add(Box.createVerticalStrut(12));
        p.add(t);
        p.add(Box.createVerticalStrut(6));
        p.add(texto(sub, 13f, Theme.textMuted()));
        p.add(Box.createVerticalStrut(18));
        return p;
    }

    private static JComponent punto(char icono, String titulo, String detalle) {
        JPanel p = new JPanel(new BorderLayout(14, 0));
        p.setAlignmentX(LEFT_ALIGNMENT);
        p.setBorder(new EmptyBorder(0, 0, 14, 0));
        JLabel i = new JLabel(Icons.icon(icono, 18f, Theme.ACENTO));
        i.setVerticalAlignment(JLabel.TOP);
        JLabel t = new JLabel(titulo);
        t.setFont(t.getFont().deriveFont(Font.BOLD, 13.5f));
        JPanel textos = new JPanel(new BorderLayout(0, 3));
        textos.add(t, BorderLayout.NORTH);
        textos.add(texto(detalle, 12f, Theme.textMuted()), BorderLayout.CENTER);
        p.add(i, BorderLayout.WEST);
        p.add(textos, BorderLayout.CENTER);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height));
        return p;
    }

    private static JPanel fila(JComponent... partes) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS));
        p.setAlignmentX(LEFT_ALIGNMENT);
        for (JComponent c : partes) {
            c.setMaximumSize(c instanceof JTextField ? new Dimension(130, 32) : null);
            p.add(c);
            p.add(Box.createHorizontalStrut(8));
        }
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36)); // que no se estire a lo alto
        return p;
    }

    private static JLabel texto(String valor, float tamano, Color color) {
        JLabel l = new JLabel();
        l.setFont(l.getFont().deriveFont(tamano));
        l.setAlignmentX(LEFT_ALIGNMENT);
        escribir(l, valor, color);
        return l;
    }

    /** El HTML hace que el texto largo baje de renglón. */
    private static void escribir(JLabel l, String valor, Color color) {
        l.setText("<html><body style='width:310px'>" + valor.replace("&", "&amp;").replace("<", "&lt;") + "</body></html>");
        l.setForeground(color);
    }

    private static JButton boton(String texto) {
        JButton b = new JButton(texto);
        b.putClientProperty("JButton.buttonType", "roundRect");
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }
}
