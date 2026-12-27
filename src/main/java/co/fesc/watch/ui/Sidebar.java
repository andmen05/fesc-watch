package co.fesc.watch.ui;

import co.fesc.watch.core.model.Course;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import java.awt.Rectangle;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import java.util.function.LongFunction;
import java.util.function.ToIntFunction;

/** Panel lateral: logo, navegación, cursos (con scroll propio) y usuario. */
public final class Sidebar extends JPanel {

    public static final int ANCHO = 240;

    private final UiState ui;
    private final LongConsumer alCurso;
    private final Map<UiState.Vista, SidebarItem> nav = new EnumMap<>(UiState.Vista.class);
    private final JPanel cursos = new JPanel();

    public Sidebar(UiState ui, Consumer<UiState.Vista> alVista, LongConsumer alCurso,
                   String nombre, String detalle) {
        this.ui = ui;
        this.alCurso = alCurso;
        setLayout(new BorderLayout());
        setOpaque(false);
        setPreferredSize(new Dimension(ANCHO, 0));
        setBorder(new EmptyBorder(18, 12, 14, 12));

        JPanel arriba = new JPanel();
        arriba.setOpaque(false);
        arriba.setLayout(new BoxLayout(arriba, BoxLayout.Y_AXIS));
        arriba.add(logo());
        arriba.add(Box.createVerticalStrut(18));
        for (UiState.Vista v : UiState.Vista.values()) {
            SidebarItem item = new SidebarItem(Icons.icon(v.icono, 15f, null), null, v.label,
                    () -> alVista.accept(v));
            item.setAlignmentX(LEFT_ALIGNMENT);
            nav.put(v, item);
            arriba.add(item);
            arriba.add(Box.createVerticalStrut(2));
        }
        arriba.add(Box.createVerticalStrut(12));
        arriba.add(separador());
        arriba.add(Box.createVerticalStrut(12));
        JLabel titulo = new JLabel("FILTRAR POR CURSO");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 10.5f));
        titulo.setForeground(Theme.textMuted());
        titulo.setBorder(new EmptyBorder(0, 14, 6, 0));
        titulo.setAlignmentX(LEFT_ALIGNMENT);
        arriba.add(titulo);

        cursos.setOpaque(false);
        cursos.setLayout(new BoxLayout(cursos, BoxLayout.Y_AXIS));
        // Envoltorio para que BoxLayout no reparta alto extra entre las filas.
        JPanel envoltorio = new AnchoFijo();
        envoltorio.add(cursos, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(envoltorio);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

        add(arriba, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(usuario(nombre, detalle), BorderLayout.SOUTH);
        seleccionar(ui.vista);
    }

    /** Marca la vista activa en la navegación. */
    public void seleccionar(UiState.Vista vista) {
        nav.forEach((v, item) -> item.activo(v == vista));
    }

    public void contadores(Map<UiState.Vista, Integer> valores) {
        nav.forEach((v, item) -> item.contador(valores.getOrDefault(v, 0)));
    }

    /** Rehace la lista de cursos con su color y número de pendientes. */
    public void cursos(List<Course> lista, LongFunction<Color> color, ToIntFunction<Course> pendientes) {
        cursos.removeAll();
        for (Course c : lista) {
            Color punto = c.isAll() ? Theme.ACENTO : color.apply(c.id());
            String nombre = c.isAll() ? "Todos los cursos" : c.shortName();
            SidebarItem item = new SidebarItem(null, punto, nombre, () -> alCurso.accept(c.id()));
            item.contador(pendientes.applyAsInt(c));
            item.activo(c.id() == ui.cursoSeleccionado);
            item.setAlignmentX(LEFT_ALIGNMENT);
            cursos.add(item);
        }
        cursos.revalidate();
        cursos.repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(Theme.sidebarFondo());
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(Theme.borde());
        g.fillRect(getWidth() - 1, 0, 1, getHeight());
        super.paintComponent(g);
    }

    private JComponent logo() {
        JPanel panel = new JPanel(new BorderLayout(10, 0));
        panel.setOpaque(false);
        panel.setBorder(new EmptyBorder(0, 6, 0, 0));
        panel.setAlignmentX(LEFT_ALIGNMENT);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

        JComponent cuadro = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                Marca.pintar(g2, 0, 1, 38);
                g2.dispose();
            }
        };
        cuadro.setPreferredSize(new Dimension(38, 38));

        JPanel textos = new JPanel();
        textos.setOpaque(false);
        textos.setLayout(new BoxLayout(textos, BoxLayout.Y_AXIS));
        JLabel marca = new JLabel("FESC Watch");
        marca.setFont(marca.getFont().deriveFont(Font.BOLD, 15f));
        JLabel sub = new JLabel("Aula Virtual FESC");
        sub.setFont(sub.getFont().deriveFont(11f));
        sub.setForeground(Theme.textMuted());
        textos.add(Box.createVerticalGlue());
        textos.add(marca);
        textos.add(sub);
        textos.add(Box.createVerticalGlue());

        panel.add(cuadro, BorderLayout.WEST);
        panel.add(textos, BorderLayout.CENTER);
        return panel;
    }

    private static JComponent separador() {
        JPanel linea = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.borde());
                g.fillRect(6, 0, getWidth() - 12, 1);
            }
        };
        linea.setOpaque(false);
        linea.setAlignmentX(LEFT_ALIGNMENT);
        linea.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        linea.setPreferredSize(new Dimension(0, 1));
        return linea;
    }

    private static JComponent usuario(String nombre, String detalle) {
        RoundedPanel tarjeta = new RoundedPanel().arco(12);
        tarjeta.setLayout(new BorderLayout(10, 0));
        tarjeta.setBorder(new EmptyBorder(10, 10, 10, 10));

        String iniciales = iniciales(nombre);
        JLabel avatar = new JLabel(iniciales) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.ACENTO);
                g2.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        avatar.setPreferredSize(new Dimension(34, 34));
        avatar.setHorizontalAlignment(JLabel.CENTER);
        avatar.setForeground(Color.WHITE);
        avatar.setFont(avatar.getFont().deriveFont(Font.BOLD, 12f));

        JPanel textos = new JPanel();
        textos.setOpaque(false);
        textos.setLayout(new BoxLayout(textos, BoxLayout.Y_AXIS));
        JLabel n = new JLabel(nombre);
        n.setFont(n.getFont().deriveFont(Font.BOLD, 12f));
        n.setToolTipText(nombre);
        JLabel d = new JLabel(detalle);
        d.setFont(d.getFont().deriveFont(11f));
        d.setForeground(Theme.textMuted());
        textos.add(Box.createVerticalGlue());
        textos.add(n);
        textos.add(d);
        textos.add(Box.createVerticalGlue());
        n.setAlignmentX(Component.LEFT_ALIGNMENT);
        d.setAlignmentX(Component.LEFT_ALIGNMENT);

        tarjeta.add(avatar, BorderLayout.WEST);
        tarjeta.add(textos, BorderLayout.CENTER);

        JPanel margen = new JPanel(new BorderLayout());
        margen.setOpaque(false);
        margen.setBorder(new EmptyBorder(12, 0, 0, 0));
        margen.add(tarjeta);
        return margen;
    }

    /** Sigue el ancho del viewport: los nombres largos se recortan con "…" en vez de cortarse. */
    static final class AnchoFijo extends JPanel implements Scrollable {
        AnchoFijo() {
            super(new BorderLayout());
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle r, int orientacion, int direccion) {
            return 18;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle r, int orientacion, int direccion) {
            return r.height;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    static String iniciales(String nombre) {
        StringBuilder sb = new StringBuilder();
        for (String parte : nombre.trim().split("\\s+")) {
            if (!parte.isEmpty() && sb.length() < 2) {
                sb.append(parte.charAt(0));
            }
        }
        return sb.length() == 0 ? "?" : sb.toString().toUpperCase(Locale.ROOT);
    }
}
