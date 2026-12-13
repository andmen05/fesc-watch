package co.fesc.watch.ui;

import co.fesc.watch.core.Fechas;
import co.fesc.watch.core.model.EventoAcademico;
import co.fesc.watch.core.model.Item;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.MouseInfo;
import java.awt.PointerInfo;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.LongFunction;
import java.util.function.Supplier;

/** Panel que se abre desde el icono junto al reloj: lo urgente de un vistazo. */
public final class PanelBandeja {

    /** Lo que se muestra en este momento. */
    public record Datos(List<Item> items, List<EventoAcademico> eventos, LongFunction<Color> color,
                        long actualizado, boolean cargando) {
    }

    public record Acciones(Runnable abrirApp, Runnable sincronizar, Runnable calculadora, Runnable salir,
                           Consumer<Item> abrirItem, Consumer<LocalDate> verDia,
                           Runnable verAtrasadas, Runnable verFechas) {
    }

    private static final int ANCHO = 372;
    private static final int MAX_ENTREGAS = 4;
    private static final Locale ES = Locale.forLanguageTag("es-CO");

    private final Supplier<Datos> datos;
    private final Acciones acciones;
    private JDialog ventana;
    private long cerradoEn;

    public PanelBandeja(Supplier<Datos> datos, Acciones acciones) {
        this.datos = datos;
        this.acciones = acciones;
    }

    /** Clic en el icono: abre el panel, o lo cierra si ya estaba abierto. */
    public void alternar() {
        // El propio clic le quita el foco al panel y lo cierra antes de llegar aqui.
        if (abierto() || System.currentTimeMillis() - cerradoEn < 300) {
            cerrar();
            return;
        }
        if (ventana == null) {
            ventana = crear();
        }
        ventana.setContentPane(contenido(datos.get(), Fechas.ahora()));
        ventana.pack();
        ubicar();
        ventana.setVisible(true);
        ventana.toFront();
        ventana.requestFocus();
    }

    private boolean abierto() {
        return ventana != null && ventana.isVisible();
    }

    private JDialog crear() {
        JDialog d = new JDialog((java.awt.Frame) null, "FESC Watch");
        d.setUndecorated(true);
        d.getRootPane().setWindowDecorationStyle(JRootPane.NONE);
        d.setBackground(new Color(0, 0, 0, 0));
        d.setAlwaysOnTop(true);
        // Con el login abierto tambien debe poderse salir desde la bandeja.
        d.setModalExclusionType(Dialog.ModalExclusionType.APPLICATION_EXCLUDE);
        d.getRootPane().registerKeyboardAction(e -> cerrar(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.addWindowFocusListener(new WindowAdapter() {
            @Override
            public void windowLostFocus(WindowEvent e) {
                cerrar();
            }
        });
        return d;
    }

    /** Repinta con datos nuevos si esta abierto. */
    public void actualizar() {
        if (!abierto()) {
            return;
        }
        int abajo = ventana.getY() + ventana.getHeight();
        ventana.setContentPane(contenido(datos.get(), Fechas.ahora()));
        ventana.pack();
        ventana.setLocation(ventana.getX(), abajo - ventana.getHeight());
    }

    /** Se oculta, no se destruye: un dispose() durante el cambio de foco tumba el hilo AWT-Windows del JDK. */
    private void cerrar() {
        if (abierto()) {
            cerradoEn = System.currentTimeMillis();
            ventana.setVisible(false);
        }
    }

    /** Encima del puntero, sin salirse del area util ni tapar la barra de tareas. */
    private void ubicar() {
        PointerInfo puntero = MouseInfo.getPointerInfo();
        if (puntero == null) {
            ventana.setLocationRelativeTo(null);
            return;
        }
        var gc = puntero.getDevice().getDefaultConfiguration();
        Rectangle area = gc.getBounds();
        Insets barra = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        int margen = 12;
        int minX = area.x + barra.left + margen;
        int minY = area.y + barra.top + margen;
        int maxX = area.x + area.width - barra.right - margen - ventana.getWidth();
        int maxY = area.y + area.height - barra.bottom - margen - ventana.getHeight();
        int x = puntero.getLocation().x - ventana.getWidth() / 2;
        int y = puntero.getLocation().y - ventana.getHeight() - margen;
        ventana.setLocation(Math.max(minX, Math.min(x, maxX)), Math.max(minY, Math.min(y, maxY)));
    }

    // ------------------------------------------------------------- contenido

    JComponent contenido(Datos d, long ahora) {
        List<Item> proximas = proximas(d.items(), ahora);
        long atrasadas = d.items().stream()
                .filter(i -> i.isPending() && i.hasDue() && i.due() < ahora).count();

        RoundedPanel raiz = new RoundedPanel().arco(18);
        raiz.setLayout(new BoxLayout(raiz, BoxLayout.Y_AXIS));
        raiz.setBorder(new EmptyBorder(14, 14, 12, 14));

        agregar(raiz, cabecera(d, ahora), 12);
        agregar(raiz, semana(d.items(), ahora), 14);

        agregar(raiz, rotulo("Próximas entregas"), 4);
        if (proximas.isEmpty()) {
            JLabel nada = etiqueta(d.actualizado() > 0 ? "Nada por entregar. Vas al día." : "Aún no hay datos del aula.",
                    Font.PLAIN, 12.5f, Theme.textMuted());
            nada.setBorder(new EmptyBorder(6, 8, 6, 8));
            agregar(raiz, nada, 2);
        }
        for (Item item : proximas.subList(0, Math.min(MAX_ENTREGAS, proximas.size()))) {
            long falta = item.due() - ahora;
            Color tiempo = falta < 86_400L ? Theme.ROJO : falta < 3 * 86_400L ? Theme.AMBAR : Theme.textMuted();
            agregar(raiz, fila(d.color().apply(item.courseId()), item.title(),
                    item.courseName() + "  ·  " + Fechas.fechaHora(item.due()),
                    Fechas.relativo(item.due(), ahora), tiempo,
                    () -> acciones.abrirItem().accept(item)), 2);
        }
        if (atrasadas > 0) {
            agregar(raiz, fila(Theme.ROJO, atrasadas == 1 ? "1 entrega atrasada" : atrasadas + " entregas atrasadas",
                    "Revisa si el aula aún las recibe", "Ver", Theme.textMuted(), acciones.verAtrasadas()), 2);
        }

        LocalDate hoy = Fechas.zdt(ahora).toLocalDate();
        EventoAcademico evento = proximaFecha(d.eventos(), hoy);
        if (evento != null) {
            raiz.add(Box.createVerticalStrut(8));
            agregar(raiz, rotulo("Próxima fecha FESC"), 4);
            agregar(raiz, fila(FechasPanel.color(evento.categoria()), evento.titulo(), evento.rangoBonito(),
                    cuenta(evento, hoy), Theme.textMuted(), acciones.verFechas()), 2);
        }

        raiz.add(Box.createVerticalStrut(10));
        agregar(raiz, pie(), 0);
        raiz.setPreferredSize(new Dimension(ANCHO, raiz.getPreferredSize().height));
        return raiz;
    }

    private JComponent cabecera(Datos d, long ahora) {
        JComponent logo = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Marca.pintar(g2, 0, 1, 36);
                g2.dispose();
            }
        };
        logo.setPreferredSize(new Dimension(36, 38));

        String estado = d.cargando() ? "Actualizando…"
                : d.actualizado() > 0 ? "Actualizado " + Fechas.relativo(d.actualizado(), ahora) : "Sin datos todavía";
        JPanel textos = new JPanel(new GridLayout(2, 1));
        textos.setOpaque(false);
        textos.add(etiqueta("FESC Watch", Font.BOLD, 15f, Theme.texto()));
        textos.add(etiqueta(estado, Font.PLAIN, 11.5f, Theme.textMuted()));

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 2, 0));
        botones.setOpaque(false);
        JButton sincronizar = TopBar.icono(new JButton(), Icons.SINCRONIZAR, "Sincronizar ahora", () -> {
            acciones.sincronizar().run();
            actualizar();
        });
        sincronizar.setEnabled(!d.cargando());
        botones.add(sincronizar);
        botones.add(TopBar.icono(new JButton(), Icons.CALCULADORA, "Calculadora de notas", () -> {
            cerrar();
            acciones.calculadora().run();
        }));

        JPanel fila = new JPanel(new BorderLayout(10, 0));
        fila.setOpaque(false);
        fila.add(logo, BorderLayout.WEST);
        fila.add(textos, BorderLayout.CENTER);
        fila.add(botones, BorderLayout.EAST);
        return fila;
    }

    /** Siete dias desde hoy con cuantas entregas tiene cada uno. */
    private JComponent semana(List<Item> items, long ahora) {
        LocalDate hoy = Fechas.zdt(ahora).toLocalDate();
        int[] carga = cargaSemanal(items, ahora);
        JPanel tira = new JPanel(new GridLayout(1, 7, 4, 0));
        tira.setOpaque(false);
        for (int i = 0; i < 7; i++) {
            LocalDate dia = hoy.plusDays(i);
            int n = carga[i];
            String nombre = i == 0 ? "hoy" : dia.getDayOfWeek().getDisplayName(TextStyle.SHORT, ES).replace(".", "");
            JButton celda = boton(() -> acciones.verDia().accept(dia));
            celda.setLayout(new GridLayout(3, 1));
            celda.setBorder(new EmptyBorder(5, 0, 5, 0));
            celda.add(centrada(etiqueta(nombre, Font.PLAIN, 11f, i == 0 ? Theme.texto() : Theme.textMuted())));
            celda.add(centrada(etiqueta(String.valueOf(dia.getDayOfMonth()), Font.BOLD, 14f, Theme.texto())));
            celda.add(centrada(etiqueta(n == 0 ? "–" : "● " + n, Font.BOLD, 11f, n == 0 ? Theme.textMuted() : Theme.ACENTO)));
            celda.putClientProperty("fondo", i == 0);
            String ayuda = Fechas.dia(dia.atStartOfDay(Fechas.ZONA).toEpochSecond()) + ": "
                    + (n == 0 ? "sin entregas" : n == 1 ? "1 entrega" : n + " entregas");
            celda.setToolTipText(ayuda);
            celda.getAccessibleContext().setAccessibleName(ayuda);
            tira.add(celda);
        }
        return tira;
    }

    private JComponent fila(Color color, String titulo, String detalle, String derecha, Color colorDerecha,
                            Runnable accion) {
        JButton fila = boton(accion);
        fila.setLayout(new BorderLayout(10, 0));
        fila.setBorder(new EmptyBorder(6, 8, 6, 8));
        JComponent punto = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = suave(g);
                g2.setColor(color);
                g2.fillOval(0, (getHeight() - 8) / 2, 8, 8);
                g2.dispose();
            }
        };
        punto.setPreferredSize(new Dimension(8, 8));
        JPanel textos = new JPanel(new GridLayout(2, 1, 0, 1));
        textos.setOpaque(false);
        textos.add(etiqueta(titulo, Font.BOLD, 12.5f, Theme.texto()));
        textos.add(etiqueta(detalle, Font.PLAIN, 11f, Theme.textMuted()));
        fila.add(punto, BorderLayout.WEST);
        fila.add(textos, BorderLayout.CENTER);
        fila.add(etiqueta(derecha, Font.BOLD, 11.5f, colorDerecha), BorderLayout.EAST);
        fila.getAccessibleContext().setAccessibleName(titulo + ", " + detalle + ", " + derecha);
        return fila;
    }

    private JComponent pie() {
        JButton abrir = new JButton("Abrir FESC Watch");
        abrir.setBackground(Theme.ACENTO);
        abrir.setForeground(Color.WHITE);
        JButton salir = new JButton("Salir");
        salir.setToolTipText("Cierra la app del todo: deja de avisarte en este equipo");
        abrir.addActionListener(e -> {
            cerrar();
            acciones.abrirApp().run();
        });
        salir.addActionListener(e -> acciones.salir().run());
        for (JButton b : List.of(abrir, salir)) {
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.setPreferredSize(new Dimension(b.getPreferredSize().width, 34));
        }
        JPanel fila = new JPanel(new BorderLayout(8, 0));
        fila.setOpaque(false);
        fila.add(abrir, BorderLayout.CENTER);
        fila.add(salir, BorderLayout.EAST);
        return fila;
    }

    // ---------------------------------------------------------------- piezas

    /** Boton plano que sirve de fila o celda: fondo al pasar el mouse o con el foco del teclado. */
    private JButton boton(Runnable accion) {
        JButton b = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                boolean activo = getModel().isRollover() || isFocusOwner();
                if (activo || Boolean.TRUE.equals(getClientProperty("fondo"))) {
                    Graphics2D g2 = suave(g);
                    g2.setColor(Theme.hover());
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                    if (activo) {
                        g2.setColor(isFocusOwner() ? Theme.ACENTO : Theme.borde());
                        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                    }
                    g2.dispose();
                }
            }

            // Con layout propio, el boton mide lo que midan sus hijos.
            @Override
            public Dimension getPreferredSize() {
                return getLayout() == null ? super.getPreferredSize() : getLayout().preferredLayoutSize(this);
            }
        };
        b.setContentAreaFilled(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> {
            cerrar();
            accion.run();
        });
        return b;
    }

    private static Graphics2D suave(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        return g2;
    }

    private static JLabel etiqueta(String texto, int estilo, float tamano, Color color) {
        JLabel l = new JLabel();
        l.putClientProperty("html.disable", true); // los titulos vienen del aula
        l.setText(texto);
        l.setFont(l.getFont().deriveFont(estilo, tamano));
        l.setForeground(color);
        return l;
    }

    private static JLabel centrada(JLabel l) {
        l.setHorizontalAlignment(JLabel.CENTER);
        return l;
    }

    private static JComponent rotulo(String texto) {
        JLabel l = etiqueta(texto, Font.BOLD, 11.5f, Theme.textMuted());
        l.setBorder(new EmptyBorder(0, 8, 0, 0));
        return l;
    }

    private static void agregar(JPanel raiz, JComponent hijo, int espacio) {
        hijo.setAlignmentX(Component.LEFT_ALIGNMENT);
        hijo.setMaximumSize(new Dimension(Integer.MAX_VALUE, hijo.getPreferredSize().height));
        raiz.add(hijo);
        raiz.add(Box.createVerticalStrut(espacio));
    }

    // ---------------------------------------------------------------- calculo

    static List<Item> proximas(List<Item> items, long ahora) {
        return items.stream()
                .filter(i -> i.isPending() && i.hasDue() && i.due() >= ahora)
                .sorted(Comparator.comparingLong(Item::due))
                .toList();
    }

    /** Entregas por hacer de hoy y los seis dias siguientes; lo que ya vencio hoy no cuenta. */
    static int[] cargaSemanal(List<Item> items, long ahora) {
        int[] carga = new int[7];
        LocalDate hoy = Fechas.zdt(ahora).toLocalDate();
        for (Item item : proximas(items, ahora)) {
            long dia = hoy.until(Fechas.zdt(item.due()).toLocalDate(), java.time.temporal.ChronoUnit.DAYS);
            if (dia < 7) {
                carga[(int) dia]++;
            }
        }
        return carga;
    }

    /** La fecha oficial con el siguiente plazo: el cierre si ya empezo, el inicio si no. */
    static EventoAcademico proximaFecha(List<EventoAcademico> eventos, LocalDate hoy) {
        return eventos.stream()
                .filter(e -> !e.terminado(hoy) && e.categoria() != EventoAcademico.Categoria.PERIODO)
                .min(Comparator.comparingLong(e -> e.enCurso(hoy) ? e.diasParaFin(hoy) : e.diasParaInicio(hoy)))
                .orElse(null);
    }

    static String cuenta(EventoAcademico evento, LocalDate hoy) {
        boolean cierra = evento.enCurso(hoy) && evento.esRango();
        long dias = cierra ? evento.diasParaFin(hoy) : evento.diasParaInicio(hoy);
        String cuando = dias == 0 ? "hoy" : dias == 1 ? "mañana" : "en " + dias + " d";
        return cierra ? "cierra " + cuando : cuando;
    }
}
