package co.fesc.watch.ui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.Locale;

/** Calculadora de notas con los pesos oficiales de la FESC: 25/25/20/30. */
public final class CalculadoraDialog extends JDialog {

    private final JTextField p1 = campo();
    private final JTextField p2 = campo();
    private final JTextField p3 = campo();
    private final JTextField examen = campo();
    private final JTextField meta = campo();
    private final JLabel resultado = new JLabel(" ");

    private CalculadoraDialog(Window duenio) {
        super(duenio, "Calculadora de notas", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getRootPane().registerKeyboardAction(e -> dispose(),
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel raiz = new JPanel(new BorderLayout(0, 14));
        raiz.setBorder(new EmptyBorder(20, 22, 18, 22));
        raiz.setBackground(Theme.fondo());

        JLabel titulo = new JLabel("¿Cuánto necesito para pasar?");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 17f));
        titulo.setForeground(Theme.textMuted());

        JLabel pista = new JLabel("Pesos oficiales FESC: 1er previo 25% · 2do previo 25% · 3era nota 20% · final 30%");
        pista.setFont(pista.getFont().deriveFont(11f));
        pista.setForeground(Theme.textMuted());

        JPanel encabezado = new JPanel();
        encabezado.setOpaque(false);
        encabezado.setLayout(new BoxLayout(encabezado, BoxLayout.Y_AXIS));
        encabezado.add(titulo);
        encabezado.add(Box.createVerticalStrut(3));
        encabezado.add(pista);

        JPanel campos = new JPanel(new GridLayout(2, 4, 10, 6));
        campos.setOpaque(false);
        campos.add(etiqueta("1er previo (25%)"));
        campos.add(etiqueta("2do previo (25%)"));
        campos.add(etiqueta("3era nota (20%)"));
        campos.add(etiqueta("Examen final (30%)"));
        campos.add(p1);
        campos.add(p2);
        campos.add(p3);
        campos.add(examen);

        JPanel metaPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        metaPanel.setOpaque(false);
        JLabel metaEtiqueta = new JLabel("Quiero pasar con:");
        metaEtiqueta.setForeground(Theme.textMuted());
        meta.setPreferredSize(new Dimension(70, 30));
        meta.setText("3.0");
        metaPanel.add(metaEtiqueta);
        metaPanel.add(meta);
        metaPanel.add(new JLabel("(0.0 a 5.0)"));

        resultado.setFont(resultado.getFont().deriveFont(Font.BOLD, 13f));
        resultado.setForeground(Theme.ACENTO);

        JButton cerrar = new JButton("Cerrar");
        cerrar.putClientProperty("JButton.buttonType", "roundRect");
        cerrar.addActionListener(e -> dispose());
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        pie.setOpaque(false);
        pie.add(cerrar);

        JPanel cuerpo = new JPanel();
        cuerpo.setOpaque(false);
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.add(campos);
        cuerpo.add(Box.createVerticalStrut(12));
        cuerpo.add(metaPanel);
        cuerpo.add(Box.createVerticalStrut(14));
        // BoxLayout desplaza al hijo si las alineaciones no coinciden: todas a la izquierda.
        campos.setAlignmentX(Component.LEFT_ALIGNMENT);
        metaPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        resultado.setAlignmentX(Component.LEFT_ALIGNMENT);
        cuerpo.add(resultado);

        raiz.add(encabezado, BorderLayout.NORTH);
        raiz.add(cuerpo, BorderLayout.CENTER);
        raiz.add(pie, BorderLayout.SOUTH);

        setContentPane(raiz);
        setSize(520, 340); // alto para 3 líneas de resultado
        setLocationRelativeTo(duenio);
        setResizable(false);

        DocumentListener escucha = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                calcular();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                calcular();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                calcular();
            }
        };
        for (JTextField c : new JTextField[]{p1, p2, p3, examen, meta}) {
            c.getDocument().addDocumentListener(escucha);
        }
        calcular();
    }

    public static void show(Window duenio) {
        new CalculadoraDialog(duenio).setVisible(true);
    }

    private static JTextField campo() {
        JTextField campo = new JTextField();
        campo.setPreferredSize(new Dimension(90, 30));
        campo.putClientProperty("JTextField.placeholderText", "0.0");
        return campo;
    }

    private static JLabel etiqueta(String texto) {
        JLabel etiqueta = new JLabel(texto);
        etiqueta.setFont(etiqueta.getFont().deriveFont(Font.BOLD, 10.5f));
        etiqueta.setForeground(Theme.textMuted());
        return etiqueta;
    }

    private void calcular() {
        Resultado r = evaluar(opcional(p1.getText()), opcional(p2.getText()),
                opcional(p3.getText()), opcional(examen.getText()), numero(meta.getText(), 3.0));
        resultado.setForeground(r.color());
        resultado.setText(r.html() ? "<html><body style='width:330px'>" + escapar(r.texto()) + "</body></html>"
                : r.texto());
    }

    record Resultado(String texto, java.awt.Color color, boolean html) {}

    /** Cálculo puro (sin Swing) para poder verificarlo: ver CalculadoraCheck. */
    static Resultado evaluar(Double n1, Double n2, Double n3, Double n4, double metaFinal) {
        double acumulado = (n1 == null ? 0 : n1) * 0.25
                + (n2 == null ? 0 : n2) * 0.25
                + (n3 == null ? 0 : n3) * 0.20
                + (n4 == null ? 0 : n4) * 0.30;
        // Las notas vacías son pendientes: se despeja el promedio que necesitan, no se cuentan como 0.
        double pesoPendiente = (n1 == null ? 0.25 : 0) + (n2 == null ? 0.25 : 0)
                + (n3 == null ? 0.20 : 0) + (n4 == null ? 0.30 : 0);
        java.util.List<String> faltan = new java.util.ArrayList<>();
        if (n1 == null) faltan.add("1er previo");
        if (n2 == null) faltan.add("2do previo");
        if (n3 == null) faltan.add("3ra nota");
        if (n4 == null) faltan.add("examen final");
        String enQue = faltan.isEmpty() ? "" : faltan.size() == 1 ? "en " + faltan.get(0)
                : "de promedio entre " + String.join(", ", faltan.subList(0, faltan.size() - 1))
                        + " y " + faltan.get(faltan.size() - 1);

        if (n1 == null && n2 == null && n3 == null && n4 == null) {
            return new Resultado("Escribe las notas que ya tienes y te digo cuánto falta.", Theme.textMuted(), false);
        }

        StringBuilder texto = new StringBuilder();

        java.awt.Color color;
        if (pesoPendiente == 0) {
            double total = acumulado;
            texto.append("Nota final estimada: ").append(fmt(total)).append(". ");
            color = total >= metaFinal ? Theme.VERDE : Theme.ROJO;
        } else {
            double necesaria = (metaFinal - acumulado) / pesoPendiente;
            if (necesaria <= 0) {
                texto.append("Ya aseguraste la materia: con el acumulado de ")
                        .append(fmt(acumulado)).append(" pasas aunque saques 0 en lo que falta.");
                color = Theme.VERDE;
            } else if (necesaria > 5.0) {
                texto.append("Ni con 5.0 en lo que falta alcanzas ")
                        .append(fmt(metaFinal)).append(". Necesitarías ")
                        .append(fmt(necesaria)).append(" ").append(enQue)
                        .append(" (imposible en la escala 0–5).");
                color = Theme.ROJO;
            } else {
                texto.append("Con ").append(fmt(acumulado)).append(" acumulado, necesitas ")
                        .append(fmt(necesaria)).append(" ").append(enQue).append(" para llegar a ")
                        .append(fmt(metaFinal)).append(".");
                color = Theme.AMBAR;
            }
        }
        return new Resultado(texto.toString(), color, true);
    }

    private static Double opcional(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            double n = Double.parseDouble(valor.trim().replace(',', '.'));
            if (n < 0 || n > 5) {
                return null;
            }
            return n;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static double numero(String valor, double porDefecto) {
        if (valor == null || valor.isBlank()) {
            return porDefecto;
        }
        try {
            double n = Double.parseDouble(valor.trim().replace(',', '.'));
            return (n < 0 || n > 5) ? porDefecto : n;
        } catch (NumberFormatException e) {
            return porDefecto;
        }
    }

    private static String fmt(double valor) {
        return String.format(Locale.US, "%.1f", valor);
    }

    private static String escapar(String valor) {
        if (valor == null) {
            return "";
        }
        return valor.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
