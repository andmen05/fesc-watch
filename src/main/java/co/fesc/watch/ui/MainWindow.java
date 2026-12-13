package co.fesc.watch.ui;

import co.fesc.watch.core.AppService;
import co.fesc.watch.core.Fechas;
import co.fesc.watch.core.MoodleException;
import co.fesc.watch.core.model.Alerta;
import co.fesc.watch.core.model.Course;
import co.fesc.watch.core.model.EventoAcademico;
import co.fesc.watch.core.model.Item;
import co.fesc.watch.export.IcsExporter;
import co.fesc.watch.notify.Telegram;
import co.fesc.watch.notify.ToastQueue;
import co.fesc.watch.notify.TrayManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.EnumMap;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Ventana principal: resumen, cursos, tarjetas y avisos. */
public final class MainWindow extends JFrame {

    private final AppService app;
    /** Vista, curso, filtro y búsqueda: sobrevive al cambio de tema. */
    private final UiState ui = new UiState();
    private List<Course> courses = List.of();
    /** Todo lo que devolvio el aula, sin filtrar. */
    private List<Item> itemsCrudos = List.of();
    /** Lo que se muestra, ya filtrado por el periodo elegido. */
    private List<Item> items = List.of();
    private long fetchedAt;

    private boolean cargando;
    private boolean avisoBandejaMostrado;
    private final PanelBandeja panelBandeja = new PanelBandeja(this::datosBandeja, new PanelBandeja.Acciones(
            this::mostrarVentana, this::refreshAsync, () -> {
                mostrarVentana();
                CalculadoraDialog.show(this);
            }, () -> {
                TrayManager.remove();
                System.exit(0);
            }, this::abrir, dia -> mostrarDesdeBandeja(UiState.Vista.INICIO, UiState.Filtro.PENDIENTES, dia),
            () -> mostrarDesdeBandeja(UiState.Vista.TAREAS, UiState.Filtro.ATRASADAS, null),
            () -> mostrarDesdeBandeja(UiState.Vista.FECHAS, ui.filtro, null)));
    private JToggleButton botonAtrasadas;
    private JToggleButton chipAtrasadas;
    private MiniCalendario calendarioMini;
    private JToggleButton botonAnio;
    private long corte = co.fesc.watch.core.Fechas.inicioSemestre();
    private int ocultos;

    private final Map<Long, Integer> indiceColor = new HashMap<>();

    private Sidebar sidebar;
    private final JPanel kpis = new JPanel(new GridLayout(1, 4, 10, 0));
    private final JPanel banner = new JPanel(new BorderLayout());
    private JPanel filtros;
    private JPanel chipsFiltro;
    private final JPanel lista = new JPanel();
    private JScrollPane scrollLista;
    private final JLabel estado = new JLabel("Listo");
    private final JTextField buscar = new JTextField();
    private final JButton refrescar = new JButton();

    public MainWindow(AppService app) {
        this(app, true);
    }

    public MainWindow(AppService app, boolean autoActualizar) {
        super("FESC Watch");
        this.app = app;

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setIconImages(Marca.ICONOS);
        setMinimumSize(new Dimension(940, 620));
        setSize(1180, 780);
        setLocationRelativeTo(null);

        buscar.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                ui.busqueda = buscar.getText();
                renderLista();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                ui.busqueda = buscar.getText();
                renderLista();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                ui.busqueda = buscar.getText();
                renderLista();
            }
        });

        refrescar.addActionListener(e -> refreshAsync());

        // Atajos en el JRootPane: sobreviven a la reconstrucción del contentPane.
        getRootPane().registerKeyboardAction(e -> {
            buscar.requestFocusInWindow();
            buscar.selectAll();
        }, KeyStroke.getKeyStroke(KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);
        for (UiState.Vista v : UiState.Vista.values()) {
            getRootPane().registerKeyboardAction(e -> irA(v),
                    KeyStroke.getKeyStroke(KeyEvent.VK_1 + v.ordinal(), InputEvent.CTRL_DOWN_MASK),
                    JComponent.WHEN_IN_FOCUSED_WINDOW);
        }

        setContentPane(construir());
        aplicarDatos(null, null, 0);
        cargarCache();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                ocultarABandeja();
            }
        });

        TrayManager.install(panelBandeja::alternar, this::mostrarVentana);

        if (autoActualizar) {
            Timer auto = new Timer(20 * 60 * 1000, e -> refreshAsync());
            auto.setRepeats(true);
            auto.start();

            SwingUtilities.invokeLater(this::refreshAsync);
        }

        Timer resumen = new Timer(10 * 60 * 1000, e -> quizasResumenSemanal());
        resumen.setRepeats(true);
        resumen.start();
        SwingUtilities.invokeLater(this::quizasResumenSemanal);
    }

    /** Carga datos ya preparados (modo demo o cache externa). */
    public void precargar(List<Course> cursos, List<Item> elementos) {
        aplicarDatos(cursos, elementos, Instant.now().getEpochSecond());
    }

    // ------------------------------------------------------------- estructura

    private JComponent construir() {
        JPanel raiz = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.fondo());
                g.fillRect(0, 0, getWidth(), getHeight());
            }
        };

        String nombre = app.account() != null && app.account().fullName() != null
                && !app.account().fullName().isBlank() ? app.account().fullName().trim() : "Estudiante";
        sidebar = new Sidebar(ui, this::irA, id -> {
            ui.cursoSeleccionado = id;
            reconstruirCursos();
            renderLista();
        }, nombre, "Aula Virtual FESC");

        TopBar top = new TopBar("Hola, " + nombre.split("\\s+")[0] + " 👋", buscar, refrescar, estado,
                new TopBar.Acciones(() -> CalculadoraDialog.show(this), this::compartir,
                        this::mostrarAvisos, this::mostrarAjustes, this::cambiarTema));

        JPanel derecha = new JPanel(new BorderLayout());
        derecha.setOpaque(false);
        derecha.add(top, BorderLayout.NORTH);
        derecha.add(centro(), BorderLayout.CENTER);

        raiz.add(sidebar, BorderLayout.WEST);
        raiz.add(derecha, BorderLayout.CENTER);
        return raiz;
    }

    private JComponent centro() {
        JPanel contenido = new JPanel(new BorderLayout());
        contenido.setOpaque(false);
        contenido.setBorder(new EmptyBorder(4, 24, 0, 24));

        kpis.setOpaque(false);
        banner.setOpaque(false);
        kpis.setAlignmentX(Component.LEFT_ALIGNMENT);
        banner.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel cabecera = new JPanel();
        cabecera.setOpaque(false);
        cabecera.setLayout(new BoxLayout(cabecera, BoxLayout.Y_AXIS));
        cabecera.add(banner);
        cabecera.add(Box.createVerticalStrut(12));
        cabecera.add(kpis);
        cabecera.add(Box.createVerticalStrut(14));
        filtros = filtros();
        filtros.setAlignmentX(Component.LEFT_ALIGNMENT);
        cabecera.add(filtros);
        cabecera.add(Box.createVerticalStrut(10));

        lista.setOpaque(false);
        lista.setLayout(new BoxLayout(lista, BoxLayout.Y_AXIS));
        lista.setBorder(new EmptyBorder(2, 2, 18, 6));

        // Las tarjetas siguen el ancho visible: sin esto el calendario las tapa.
        JPanel envoltorio = new Sidebar.AnchoFijo();
        envoltorio.add(lista, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(envoltorio);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        scrollLista = scroll;

        contenido.add(cabecera, BorderLayout.NORTH);
        contenido.add(scroll, BorderLayout.CENTER);
        calendarioMini = new MiniCalendario(d -> {
            ui.dia = d;
            renderLista();
        });
        JPanel lateral = new JPanel(new BorderLayout());
        lateral.setOpaque(false);
        lateral.setBorder(new EmptyBorder(0, 14, 0, 0));
        lateral.add(calendarioMini, BorderLayout.NORTH);
        contenido.add(lateral, BorderLayout.EAST);
        return contenido;
    }

    /** Fila de filtros de la lista de tareas (chips + atrasadas + año). */
    private JPanel filtros() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);

        chipsFiltro = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        chipsFiltro.setOpaque(false);
        ButtonGroup grupo = new ButtonGroup();
        for (UiState.Filtro f : UiState.Filtro.values()) {
            JToggleButton boton = new JToggleButton(f.label);
            boton.setFocusPainted(false);
            boton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            boton.putClientProperty("JButton.buttonType", "roundRect");
            boton.setSelected(f == ui.filtro);
            boton.addActionListener(e -> {
                ui.filtro = f;
                renderLista();
            });
            if (f == UiState.Filtro.ATRASADAS) {
                chipAtrasadas = boton;
            }
            grupo.add(boton);
            chipsFiltro.add(boton);
        }

        botonAtrasadas = new JToggleButton("Mostrar atrasadas");
        estiloEnlace(botonAtrasadas);
        botonAtrasadas.setSelected(ui.mostrarAtrasadas);
        botonAtrasadas.setForeground(ui.mostrarAtrasadas ? Theme.ACENTO : Theme.textMuted());
        botonAtrasadas.setToolTipText("Mostrar u ocultar los trabajos que ya vencieron");
        botonAtrasadas.addActionListener(e -> {
            ui.mostrarAtrasadas = botonAtrasadas.isSelected();
            botonAtrasadas.setForeground(ui.mostrarAtrasadas ? Theme.ACENTO : Theme.textMuted());
            renderLista();
        });

        botonAnio = new JToggleButton("Ver todo el año");
        estiloEnlace(botonAnio);
        botonAnio.setSelected(ui.verAnio);
        botonAnio.setForeground(ui.verAnio ? Theme.ACENTO : Theme.textMuted());
        botonAnio.setToolTipText("Ver también lo del semestre anterior");
        botonAnio.addActionListener(e -> {
            ui.verAnio = botonAnio.isSelected();
            corte = ui.verAnio
                    ? co.fesc.watch.core.Fechas.inicioDelAnio()
                    : co.fesc.watch.core.Fechas.inicioSemestre();
            botonAnio.setForeground(ui.verAnio ? Theme.ACENTO : Theme.textMuted());
            recalcular();
        });

        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        derecha.setOpaque(false);
        derecha.add(botonAtrasadas);
        derecha.add(botonAnio);

        panel.add(chipsFiltro, BorderLayout.WEST);
        panel.add(derecha, BorderLayout.CENTER);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, panel.getPreferredSize().height));
        return panel;
    }

    /** Cambia de sección (sidebar, atajos Ctrl+1…7, banner, toasts). */
    private void irA(UiState.Vista v) {
        ui.vista = v;
        if (sidebar != null) {
            sidebar.seleccionar(v);
        }
        renderLista();
        if (scrollLista != null) {
            scrollLista.getVerticalScrollBar().setValue(0);
        }
    }

    /** Campana: últimos avisos (se guardan entre sesiones), el más reciente arriba. */
    private void mostrarAvisos(JComponent ancla) {
        JPopupMenu menu = new JPopupMenu();
        List<String> avisosSesion = app.state().historial();
        if (avisosSesion.isEmpty()) {
            JMenuItem nada = new JMenuItem("Sin avisos todavía");
            nada.setEnabled(false);
            menu.add(nada);
        } else {
            for (int i = avisosSesion.size() - 1; i >= 0 && i >= avisosSesion.size() - 15; i--) {
                JMenuItem fila = new JMenuItem(avisosSesion.get(i));
                fila.addActionListener(e -> irA(UiState.Vista.TAREAS));
                menu.add(fila);
            }
        }
        menu.show(ancla, 0, ancla.getHeight());
    }

    /** Abre la ventana de ajustes. */
    private void mostrarAjustes(JComponent ancla) {
        new AjustesDialog(this, app.state(), this::cambiarTema, this::cerrarSesion,
                this::sincronizarTelegram).setVisible(true);
    }

    private void cerrarSesion() {
        app.forget();
        aplicarDatos(new ArrayList<>(), new ArrayList<>(), 0);
        reconstruir();
        if (LoginDialog.show(this, app)) {
            reconstruir();
            refreshAsync();
        } else {
            System.exit(0);
        }
    }

    private JButton boton(String texto) {
        JButton boton = new JButton(texto);
        boton.putClientProperty("JButton.buttonType", "roundRect");
        boton.setFocusPainted(false);
        boton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return boton;
    }

    /** Deja un JToggleButton con aspecto de enlace discreto, sin fondo. */
    private static void estiloEnlace(JToggleButton boton) {
        boton.setFocusPainted(false);
        boton.setContentAreaFilled(false);
        boton.setBorderPainted(false);
        boton.setOpaque(false);
        boton.setForeground(Theme.textMuted());
        boton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        boton.setFont(boton.getFont().deriveFont(11.5f));
    }

    // ----------------------------------------------------------------- datos

    private void cargarCache() {
        var snapshot = app.cached();
        if (snapshot != null) {
            aplicarDatos(snapshot.courses(), snapshot.items(), snapshot.fetchedAt());
        }
    }

    private void aplicarDatos(List<Course> nuevosCursos, List<Item> nuevosItems, long cuando) {
        if (nuevosCursos != null) {
            courses = nuevosCursos;
            indiceColor.clear();
            for (int i = 0; i < courses.size(); i++) {
                indiceColor.put(courses.get(i).id(), i);
            }
        }
        if (nuevosItems != null) {
            itemsCrudos = nuevosItems;
        }
        if (cuando > 0) {
            fetchedAt = cuando;
        }
        recalcular();
    }

    /** Filtra lo crudo por el periodo elegido y vuelve a pintar todo. */
    private void recalcular() {
        List<Item> marcados = app.aplicarMarcas(itemsCrudos);
        List<Item> filtrados = AppService.vigentes(courses, marcados, corte);
        ocultos = itemsCrudos.size() - filtrados.size();
        items = filtrados;
        reconstruirCursos();
        renderKpis();
        renderLista();
    }

    private void refreshAsync() {
        if (cargando) {
            return;
        }
        cargando = true;
        refrescar.setEnabled(false);
        estado.setForeground(Theme.textMuted());
        estado.setText("Actualizando\u2026");

        new SwingWorker<AppService.Result, Void>() {
            @Override
            protected AppService.Result doInBackground() throws Exception {
                return app.refresh();
            }

            @Override
            protected void done() {
                cargando = false;
                refrescar.setEnabled(true);
                panelBandeja.actualizar();
                try {
                    AppService.Result resultado = get();
                    aplicarDatos(resultado.courses(), resultado.items(), resultado.fetchedAt());
                    sincronizarTelegram();
                    alertar(resultado.alertas());
                } catch (Exception e) {
                    error(e);
                }
            }
        }.execute();
    }

    private void error(Throwable e) {
        Throwable causa = e;
        while (causa.getCause() != null && causa.getCause() != causa) {
            causa = causa.getCause();
        }
        if (causa instanceof MoodleException me) {
            if (me.isAuthError()) {
                if (LoginDialog.show(this, app)) {
                    refreshAsync();
                    return;
                }
                estado.setForeground(Theme.ROJO);
                estado.setText("Sesion no valida");
                return;
            }
            estado.setForeground(Theme.ROJO);
            estado.setText("Aula: " + me.getMessage());
            ToastQueue.enqueue("FESC Watch", "No pude actualizar", me.getMessage(), null, null);
            return;
        }
        estado.setForeground(Theme.ROJO);
        estado.setText("Sin conexion: " + (causa.getMessage() == null ? "error" : causa.getMessage()));
        ToastQueue.enqueue("FESC Watch", "Sin conexion",
                "Revisa tu internet. Sigo mostrando los datos anteriores.", null, null);
        TrayManager.message("FESC Watch", "Sin conexion al aula");
    }

    private void alertar(List<Alerta> alertas) {
        if (alertas == null || alertas.isEmpty()) {
            return;
        }
        boolean silencio = enSilencio();
        int enviadas = 0;
        boolean fuerteEnviada = false;

        for (Alerta alerta : alertas) {
            if (enviadas >= 4) {
                break;
            }
            // De noche no molestamos por material o foros; lo urgente si pasa.
            if (silencio && (alerta.kind() == Alerta.Kind.ACTUALIZADO
                    || alerta.kind() == Alerta.Kind.INFO)) {
                continue;
            }
            boolean fuerte = esFuerte(alerta);
            String kicker = alerta.item() != null ? alerta.item().courseName() : "FESC Watch";
            String accion = alerta.item() != null && alerta.item().url() != null ? "Abrir" : null;
            Runnable run = accion != null ? () -> abrir(alerta.item()) : null;
            ToastQueue.enqueue(alerta.emoji() + "  " + kicker, alerta.title(), alerta.body(), accion, run);
            app.state().registrarAviso(Fechas.fechaHora(Instant.now().getEpochSecond()) + "  ·  " + kicker + ": " + alerta.title());

            if (fuerte && !fuerteEnviada) {
                fuerteEnviada = true;
                sonar();
                TrayManager.urgent(alerta.title(), alerta.body());
            }
            enviadas++;
        }
        app.state().save();
        // "Por vencer" y las fechas FESC las avisa el bot por su cuenta: mandarlas desde aqui las duplicaria.
        Telegram.enviar(alertas.stream()
                .filter(a -> a.kind() != Alerta.Kind.POR_VENCER && a.kind() != Alerta.Kind.ACADEMICO)
                .filter(a -> !silencio || (a.kind() != Alerta.Kind.ACTUALIZADO && a.kind() != Alerta.Kind.INFO))
                .map(a -> a.emoji() + " " + a.title() + "\n"
                        // la calificacion no sale del equipo: solo se avisa que ya esta
                        + (a.kind() == Alerta.Kind.NOTA ? a.item().courseName() + ": " + a.item().title() : a.body())
                        + (a.item() != null && a.item().url() != null ? "\n" + a.item().url() : ""))
                .toList());

        if (enviadas == 0) {
            return;
        }
        if (alertas.size() > enviadas) {
            int resto = alertas.size() - enviadas;
            ToastQueue.enqueue("FESC Watch", resto + " aviso(s) mas",
                    "Revisa la sección Tareas para verlos todos.", "Ver", () -> {
                        irA(UiState.Vista.TAREAS);
                        mostrarVentana();
                    });
        }
    }

    /** A 24 h o menos de un vencimiento: sonido y bandeja parpadeando. */
    private static boolean esFuerte(Alerta alerta) {
        if (alerta.kind() == Alerta.Kind.POR_VENCER) {
            String titulo = alerta.title() == null ? "" : alerta.title();
            return titulo.contains("24 h") || titulo.contains("6 h") || titulo.contains("1 h");
        }
        if (alerta.kind() == Alerta.Kind.ACADEMICO) {
            String titulo = alerta.title() == null ? "" : alerta.title();
            return titulo.startsWith("Hoy") || titulo.startsWith("Cierra mañana")
                    || titulo.startsWith("Último día");
        }
        return false;
    }

    private static void sonar() {
        try {
            java.awt.Toolkit.getDefaultToolkit().beep();
        } catch (Exception ignored) {
            // sin altavoz
        }
    }

    // ------------------------------------------------------------ renderizado

    private void reconstruirCursos() {
        List<Course> visibles = new ArrayList<>();
        visibles.add(Course.all());
        boolean existe = false;
        for (Course c : courses) {
            // Fuera los cursos de periodos anteriores que no aportan nada vigente.
            if (c.startDate() > 0 && c.startDate() < corte && pendientesDe(c.id()) == 0
                    && !tieneVigentes(c.id())) {
                continue;
            }
            visibles.add(c);
            existe |= c.id() == ui.cursoSeleccionado;
        }
        if (!existe) {
            ui.cursoSeleccionado = -1;
        }
        sidebar.cursos(visibles, this::color, c -> c.isAll() ? pendientes() : pendientesDe(c.id()));
        Map<UiState.Vista, Integer> contadores = new EnumMap<>(UiState.Vista.class);
        contadores.put(UiState.Vista.TAREAS, pendientes());
        sidebar.contadores(contadores);
    }

    private boolean tieneVigentes(long courseId) {
        for (Item item : items) {
            if (item.courseId() == courseId) {
                return true;
            }
        }
        return false;
    }

    private void renderKpis() {
        long ahora = Instant.now().getEpochSecond();
        int semana = 0;
        int atrasadas = 0;
        int pendientes = 0;
        int material = 0;

        for (Item item : items) {
            if (item.isPending()) {
                pendientes++;
                if (item.hasDue()) {
                    if (item.due() < ahora) {
                        atrasadas++;
                    } else if (item.due() <= ahora + 7 * 86_400L) {
                        semana++;
                    }
                }
            }
            if (item.kind() == Item.Kind.MATERIAL && item.modified() >= ahora - 7 * 86_400L) {
                material++;
            }
        }

        kpis.removeAll();
        kpis.add(new KpiCard(String.valueOf(semana), "Vencen esta semana", Theme.AMBAR));
        kpis.add(new KpiCard(String.valueOf(atrasadas), "Atrasadas", Theme.ROJO));
        kpis.add(new KpiCard(String.valueOf(pendientes), "Sin entregar", Theme.ACENTO));
        kpis.add(new KpiCard(String.valueOf(material), "Material nuevo", Theme.AZUL));
        if (chipAtrasadas != null) {
            chipAtrasadas.setText(UiState.Filtro.ATRASADAS.label + " (" + atrasadas + ")");
        }
        kpis.revalidate();
        kpis.repaint();
    }

    /** Aviso grande arriba cuando hay plata o una fecha oficial muy cerca. */
    private void renderBanner() {
        banner.removeAll();
        long ahora = Instant.now().getEpochSecond();
        LocalDate hoy = Fechas.zdt(ahora).toLocalDate();

        EventoAcademico urgente = null;
        long mejor = Long.MAX_VALUE;
        int mejorRango = Integer.MAX_VALUE;
        for (EventoAcademico evento : app.calendario().eventos()) {
            if (evento.terminado(hoy)) {
                continue;
            }
            long dias = evento.diasParaInicio(hoy);
            boolean dinero = evento.categoria() == EventoAcademico.Categoria.MATRICULA;
            boolean califica = (dinero && dias <= 15) || dias <= 3;
            if (!califica) {
                continue;
            }
            long orden = evento.enCurso(hoy) ? -1 : dias;
            // Entre dos matriculas del mismo dia, la de plata manda.
            int rango = evento.titulo().toLowerCase(Locale.ROOT).contains("financiera") ? 0 : 1;
            if (orden < mejor || (orden == mejor && rango < mejorRango)) {
                mejor = orden;
                mejorRango = rango;
                urgente = evento;
            }
        }

        if (urgente == null) {
            banner.setVisible(false);
            banner.revalidate();
            return;
        }

        Color color = FechasPanel.color(urgente.categoria());
        RoundedPanel tarjeta = new RoundedPanel().arco(14);
        tarjeta.setLayout(new BorderLayout(14, 0));
        tarjeta.setBorder(new EmptyBorder(11, 16, 11, 14));
        tarjeta.setBackground(new Color(0, 0, 0, 0));

        JPanel textos = new JPanel();
        textos.setOpaque(false);
        textos.setLayout(new BoxLayout(textos, BoxLayout.Y_AXIS));

        long dias = urgente.diasParaInicio(hoy);
        String cuenta;
        if (urgente.enCurso(hoy)) {
            long fin = urgente.diasParaFin(hoy);
            cuenta = fin == 0 ? "ÚLTIMO DÍA" : "EN CURSO \u00B7 CIERRA EN " + fin + " D";
        } else if (dias <= 0) {
            cuenta = "HOY";
        } else if (dias == 1) {
            cuenta = "MAÑANA";
        } else {
            cuenta = "EN " + dias + " DÍAS";
        }

        JLabel kicker = new JLabel(urgente.categoria().label().toUpperCase(Locale.ROOT) + "  \u00B7  " + cuenta);
        kicker.setFont(kicker.getFont().deriveFont(Font.BOLD, 10f));
        kicker.setForeground(color);
        kicker.setAlignmentX(LEFT_ALIGNMENT);

        JLabel titulo = new JLabel(urgente.titulo());
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 13.5f));
        titulo.setAlignmentX(LEFT_ALIGNMENT);

        JLabel detalle = new JLabel(urgente.rangoBonito()
                + (urgente.detalle() == null || urgente.detalle().isBlank() ? "" : "  \u00B7  " + urgente.detalle()));
        detalle.setFont(detalle.getFont().deriveFont(11f));
        detalle.setForeground(Theme.textMuted());
        detalle.setAlignmentX(LEFT_ALIGNMENT);

        textos.add(kicker);
        textos.add(Box.createVerticalStrut(2));
        textos.add(titulo);
        textos.add(Box.createVerticalStrut(2));
        textos.add(detalle);

        JButton ver = boton("Ver fechas");
        ver.addActionListener(e -> {
            irA(UiState.Vista.FECHAS);
        });

        JPanel este = new JPanel(new GridBagLayout());
        este.setOpaque(false);
        este.add(ver);

        tarjeta.add(textos, BorderLayout.CENTER);
        tarjeta.add(este, BorderLayout.EAST);
        tarjeta.setMaximumSize(new Dimension(Integer.MAX_VALUE, 86));
        tarjeta.setAlignmentX(Component.LEFT_ALIGNMENT);

        banner.add(tarjeta, BorderLayout.CENTER);
        banner.setVisible(true);
        banner.revalidate();
        banner.repaint();
    }

    private void renderLista() {
        long ahora = Instant.now().getEpochSecond();
        lista.removeAll();
        boolean inicio = ui.vista == UiState.Vista.INICIO;
        kpis.setVisible(inicio);
        if (calendarioMini != null) {
            calendarioMini.getParent().setVisible(inicio);
            calendarioMini.datos(diasConEntregas(), ui.dia);
        }
        if (inicio) {
            renderBanner();
        } else {
            banner.setVisible(false);
        }

        if (ui.vista == UiState.Vista.TAREAS && ui.filtro == UiState.Filtro.SEMANA) {
            SemanaPanel semana = new SemanaPanel(filtrados(), this::color, this::abrir);
            semana.setAlignmentX(Component.LEFT_ALIGNMENT);
            lista.add(semana);
        } else if (ui.vista == UiState.Vista.AGENDA) {
            AgendaPanel agenda = new AgendaPanel(baseFiltrada(), app.calendario(),
                    this::color, this::abrir, ahora);
            agenda.setAlignmentX(Component.LEFT_ALIGNMENT);
            lista.add(agenda);
        } else if (ui.vista == UiState.Vista.FECHAS) {
            FechasPanel fechas = new FechasPanel(app.calendario(), ahora);
            fechas.setAlignmentX(Component.LEFT_ALIGNMENT);
            lista.add(fechas);
        } else {
            List<Item> filtrados = filtrados();
            if (filtrados.isEmpty()) {
                lista.add(vacio());
            } else {
                for (Item item : filtrados) {
                    ItemCard tarjeta = new ItemCard(item, color(item.courseId()), ahora,
                            () -> abrir(item), () -> marcarEntregado(item));
                    tarjeta.setAlignmentX(Component.LEFT_ALIGNMENT);
                    tarjeta.setMaximumSize(new Dimension(Integer.MAX_VALUE, tarjeta.getPreferredSize().height));
                    lista.add(tarjeta);
                    lista.add(Box.createVerticalStrut(9));
                }
            }
        }

        lista.revalidate();
        lista.repaint();
        actualizarEstado();
        TrayManager.setPending(pendientes());
        panelBandeja.actualizar();
    }

    private JComponent vacio() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(48, 0, 0, 0));
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 220));

        JLabel texto = new JLabel(ui.mostrarAtrasadas ? "Nada por aqui. Todo al dia." : "Nada por vencer.");
        texto.setFont(texto.getFont().deriveFont(Font.BOLD, 14f));
        texto.setForeground(Theme.textMuted());
        texto.setAlignmentX(Component.CENTER_ALIGNMENT);
        panel.add(texto);

        int ocultas = atrasadas();
        if (!ui.mostrarAtrasadas && ocultas > 0) {
            panel.add(Box.createVerticalStrut(10));
            JButton ver = boton("Ver " + ocultas + (ocultas == 1 ? " atrasada" : " atrasadas"));
            ver.setAlignmentX(Component.CENTER_ALIGNMENT);
            ver.addActionListener(e -> {
                ui.mostrarAtrasadas = true;
                if (botonAtrasadas != null) {
                    botonAtrasadas.setSelected(true);
                    botonAtrasadas.setForeground(Theme.ACENTO);
                }
                renderLista();
            });
            panel.add(ver);
        }
        return panel;
    }

    private List<Item> filtrados() {
        List<Item> base = baseFiltrada();

        switch (ui.vista) {
            case MATERIAL -> {
                base.removeIf(item -> item.kind() != Item.Kind.MATERIAL && item.kind() != Item.Kind.FORO);
                base.sort(Comparator.comparingLong(Item::modified).reversed());
            }
            case NOTAS -> {
                base.removeIf(item -> !item.isGraded());
                base.sort(Comparator.comparing(Item::courseName));
            }
            case CURSOS -> {
                // Todo lo del semestre agrupado por curso, lo mas proximo primero.
                base.sort(Comparator.comparing(Item::courseName)
                        .thenComparingLong(item -> item.hasDue() ? item.due() : Long.MAX_VALUE));
            }
            case AGENDA, FECHAS -> {
                // Estas vistas filtran dentro de su propio panel.
            }
            default -> {
                if (ui.vista == UiState.Vista.INICIO && ui.dia != null) {
                    base.removeIf(item -> !item.hasDue() || !Fechas.zdt(item.due()).toLocalDate().equals(ui.dia));
                }
                switch (ui.filtro) {
                case PENDIENTES -> {
                    long ahora = Instant.now().getEpochSecond();
                    base.removeIf(item -> !item.isPending());
                    if (!ui.mostrarAtrasadas) {
                        base.removeIf(item -> item.hasDue() && item.due() < ahora);
                    }
                    // Primero lo que aun se puede entregar (lo mas proximo arriba),
                    // y despues lo vencido, empezando por lo mas reciente.
                    base.sort((a, b) -> {
                        boolean vencidaA = a.hasDue() && a.due() < ahora;
                        boolean vencidaB = b.hasDue() && b.due() < ahora;
                        if (vencidaA != vencidaB) {
                            return vencidaA ? 1 : -1;
                        }
                        long da = a.hasDue() ? a.due() : Long.MAX_VALUE;
                        long db = b.hasDue() ? b.due() : Long.MAX_VALUE;
                        return vencidaA ? Long.compare(db, da) : Long.compare(da, db);
                    });
                }
                case SEMANA -> {
                    long ahora = Instant.now().getEpochSecond();
                    long desde = Fechas.inicioDelDia(ahora);
                    long hasta = desde + 7 * 86_400L;
                    base.removeIf(item -> !item.hasDue() || item.due() < desde || item.due() >= hasta);
                    base.sort(Comparator.comparingLong(Item::due));
                }
                case ATRASADAS -> {
                    long ahora = Instant.now().getEpochSecond();
                    base.removeIf(item -> !item.isPending() || !item.hasDue() || item.due() >= ahora);
                    base.sort(Comparator.comparingLong(Item::due).reversed());
                }
                case ENTREGADAS -> {
                    base.removeIf(item -> !item.isDone());
                    base.sort(Comparator.comparingLong(Item::modified).reversed());
                }
                case TODAS -> base.sort((a, b) -> {
                    long da = a.hasDue() ? a.due() : Long.MAX_VALUE;
                    long db = b.hasDue() ? b.due() : Long.MAX_VALUE;
                    if (da != db) {
                        return Long.compare(da, db);
                    }
                    return Long.compare(b.modified(), a.modified());
                });
                }
            }
        }
        return base;
    }

    /** Días (zona Bogotá) con entregas pendientes del curso/búsqueda actuales. */
    private java.util.Set<java.time.LocalDate> diasConEntregas() {
        java.util.Set<java.time.LocalDate> dias = new java.util.HashSet<>();
        for (Item item : baseFiltrada()) {
            if (item.isPending() && item.hasDue()) {
                dias.add(Fechas.zdt(item.due()).toLocalDate());
            }
        }
        return dias;
    }

    /** Solo curso seleccionado y buscador, sin el filtro de la pestana. */
    private List<Item> baseFiltrada() {
        List<Item> base = new ArrayList<>();
        for (Item item : items) {
            if (ui.cursoSeleccionado != -1 && item.courseId() != ui.cursoSeleccionado) {
                continue;
            }
            if (!coincide(item)) {
                continue;
            }
            base.add(item);
        }
        return base;
    }

    private boolean coincide(Item item) {
        if (ui.busqueda == null || ui.busqueda.isBlank()) {
            return true;
        }
        String q = ui.busqueda.toLowerCase(Locale.ROOT).trim();
        return contiene(item.title(), q)
                || contiene(item.courseName(), q)
                || contiene(item.section(), q)
                || contiene(item.kind().label(), q);
    }

    private static boolean contiene(String valor, String q) {
        return valor != null && valor.toLowerCase(Locale.ROOT).contains(q);
    }

    private void actualizarEstado() {
        long ahora = Instant.now().getEpochSecond();
        String cuando = fetchedAt > 0 ? Fechas.relativo(fetchedAt, ahora) : "sin datos";
        int atrasadas = atrasadas();

        StringBuilder texto = new StringBuilder();
        texto.append("Actualizado ").append(cuando)
                .append("  \u00B7  ").append(pendientes()).append(" pendientes");
        if (atrasadas > 0 && !ui.mostrarAtrasadas) {
            texto.append("  \u00B7  ").append(atrasadas).append(" atrasadas ocultas");
        }
        if (ocultos > 0) {
            texto.append("  \u00B7  ").append(ocultos).append(mostrarAnio()
                    ? " fuera del año" : " de antes del semestre");
        }
        if (!items.isEmpty()) {
            texto.append("  \u00B7  ").append(items.size()).append(" elementos");
        }

        estado.setForeground(Theme.textMuted());
        estado.setText(texto.toString());

        if (botonAtrasadas != null) {
            if (ui.mostrarAtrasadas) {
                botonAtrasadas.setText("Ocultar atrasadas");
            } else {
                botonAtrasadas.setText(atrasadas > 0
                        ? "Mostrar " + atrasadas + (atrasadas == 1 ? " atrasada" : " atrasadas")
                        : "Mostrar atrasadas");
            }
            botonAtrasadas.setEnabled(atrasadas > 0 || ui.mostrarAtrasadas);
        }

        if (botonAnio != null) {
            botonAnio.setText(mostrarAnio()
                    ? "Solo semestre " + Fechas.etiquetaSemestre()
                    : "Ver todo el año");
        }
    }

    /** true si se esta mostrando el anio completo en vez de solo el semestre. */
    private boolean mostrarAnio() {
        return ui.verAnio;
    }

    /** Trabajos pendientes cuya fecha ya paso. */
    private int atrasadas() {
        long ahora = Instant.now().getEpochSecond();
        int total = 0;
        for (Item item : items) {
            if (item.isPending() && item.hasDue() && item.due() < ahora) {
                total++;
            }
        }
        return total;
    }

    private int pendientes() {
        int total = 0;
        for (Item item : items) {
            if (item.isPending()) {
                total++;
            }
        }
        return total;
    }

    private int pendientesDe(long courseId) {
        int total = 0;
        for (Item item : items) {
            if (item.isPending() && item.courseId() == courseId) {
                total++;
            }
        }
        return total;
    }

    private Color color(long courseId) {
        Integer indice = indiceColor.get(courseId);
        return Theme.courseColor(courseId, indice == null ? -1 : indice);
    }

    // --------------------------------------------------------------- acciones

    private void abrir(Item item) {
        if (item.url() == null || item.url().isBlank()) {
            return;
        }
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create(item.url()));
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "No pude abrir el enlace:\n" + item.url());
        }
    }

    private void marcarEntregado(Item item) {
        app.marcarEntregado(item);
        recalcular();
        sincronizarTelegram();
        ToastQueue.enqueue("FESC Watch", "Marcado como entregado",
                item.courseName() + ": " + item.title(), "Deshacer", () -> {
                    app.desmarcarEntregado(item);
                    recalcular();
                    sincronizarTelegram();
                });
    }

    private void sincronizarTelegram() {
        if (app.account() != null) { // en --demo no hay cuenta: no mandar datos de ejemplo
            Telegram.sincronizar(app.aplicarMarcas(itemsCrudos));
        }
    }

    private boolean enSilencio() {
        if (!app.state().silencioNocturno()) {
            return false;
        }
        int hora = Fechas.zdt(Instant.now().getEpochSecond()).getHour();
        return hora >= 23 || hora < 7;
    }

    // -------------------------------------------------------- resumen semanal

    /** Domingo despues de las 7 pm: un solo aviso con lo de la semana. */
    private void quizasResumenSemanal() {
        ZonedDateTime ahora = Fechas.zdt(Instant.now().getEpochSecond());
        if (ahora.getDayOfWeek() != java.time.DayOfWeek.SUNDAY || ahora.getHour() < 19) {
            return;
        }
        String hoy = ahora.toLocalDate().toString();
        if (hoy.equals(app.state().ultimoResumen())) {
            return;
        }
        String resumen = resumenSemanalTexto(ahora);
        app.state().ultimoResumen(hoy);
        app.state().save();

        if (resumen == null || enSilencio()) {
            return;
        }
        ToastQueue.enqueue("Resumen semanal", "Tu semana en FESC", resumen, "Ver agenda", () -> {
            irA(UiState.Vista.AGENDA);
            mostrarVentana();
        });
        TrayManager.message("FESC Watch \u00B7 Resumen semanal", resumen);
    }

    private String resumenSemanalTexto(ZonedDateTime ahora) {
        long desde = ahora.toEpochSecond();
        long hasta = desde + 7 * 86_400L;
        int entregas = 0;
        List<String> nombres = new ArrayList<>();
        for (Item item : items) {
            if (item.isPending() && item.hasDue() && item.due() >= desde && item.due() < hasta) {
                entregas++;
                if (nombres.size() < 3) {
                    nombres.add(item.title());
                }
            }
        }

        List<String> fechas = new ArrayList<>();
        LocalDate hoy = ahora.toLocalDate();
        for (EventoAcademico evento : app.calendario().eventos()) {
            if (evento.terminado(hoy)) {
                continue;
            }
            long dias = evento.diasParaInicio(hoy);
            if (dias >= 0 && dias < 7 && evento.categoria() != EventoAcademico.Categoria.PERIODO) {
                fechas.add(evento.titulo());
            }
        }

        if (entregas == 0 && fechas.isEmpty()) {
            return null;
        }

        StringBuilder texto = new StringBuilder();
        if (entregas > 0) {
            texto.append(entregas).append(entregas == 1 ? " entrega" : " entregas");
            if (!nombres.isEmpty()) {
                texto.append(": ").append(String.join(", ", nombres));
                if (entregas > nombres.size()) {
                    texto.append(" y ").append(entregas - nombres.size()).append(" mas");
                }
            }
        }
        if (!fechas.isEmpty()) {
            if (texto.length() > 0) {
                texto.append("  \u00B7  ");
            }
            texto.append("Fechas oficiales: ").append(String.join("; ", fechas));
        }
        return texto.toString();
    }

    private void compartir() {
        List<Item> conFecha = new ArrayList<>();
        for (Item item : items) {
            if (item.due() > 0) {
                conFecha.add(item);
            }
        }
        if (conFecha.isEmpty() && app.calendario().vacio()) {
            JOptionPane.showMessageDialog(this,
                    "Todavia no hay fechas para exportar.", "Compartir",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Guardar calendario FESC");
        chooser.setSelectedFile(new File("FESC-calendario.ics"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path destino = chooser.getSelectedFile().toPath();
        if (!destino.toString().toLowerCase(Locale.ROOT).endsWith(".ics")) {
            destino = Path.of(destino.toString() + ".ics");
        }
        try {
            IcsExporter.export(conFecha, app.calendario().eventos(), destino);
            int opcion = JOptionPane.showOptionDialog(this,
                    "Listo: " + destino + "\n\n"
                            + "Incluye tus entregas y las fechas oficiales de la FESC\n"
                            + "(matricula, previos, examenes finales).\n"
                            + "Mandalo por correo a tus companeros.\n"
                            + "En iPhone lo abren y tocan \"Agregar todo\".",
                    "Calendario generado",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null,
                    new Object[]{"Abrir carpeta", "Cerrar"}, "Abrir carpeta");
            if (opcion == 0 && Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(destino.getParent().toFile());
            }
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "No pude escribir el archivo:\n" + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void ocultarABandeja() {
        setVisible(false);
        System.gc(); // en bandeja: con SerialGC el heap se encoge y devuelve RAM a Windows
        if (!avisoBandejaMostrado) {
            avisoBandejaMostrado = true;
            TrayManager.message("FESC Watch sigue activo",
                    "Mira el icono junto al reloj. Te aviso cuando algo vence.");
        }
    }

    private PanelBandeja.Datos datosBandeja() {
        return new PanelBandeja.Datos(items, app.calendario().eventos(), this::color, fetchedAt, cargando);
    }

    /** El panel cuenta todos los cursos: se quitan curso y busqueda para que la lista coincida. */
    private void mostrarDesdeBandeja(UiState.Vista vista, UiState.Filtro filtro, LocalDate dia) {
        ui.vista = vista;
        ui.filtro = filtro;
        ui.dia = dia;
        ui.cursoSeleccionado = -1;
        ui.busqueda = "";
        buscar.setText("");
        reconstruir();
        mostrarVentana();
    }

    public void mostrarVentana() {
        setVisible(true);
        setExtendedState(getExtendedState() & ~JFrame.ICONIFIED);
        toFront();
        requestFocus();
    }

    /** Cambia de tema y reconstruye la ventana para que el fondo tambien cambie. */
    private void cambiarTema() {
        Theme.toggle();
        reconstruir();
    }

    /** Rehace la ventana (tema, nombre de la cuenta) conservando el scroll de la lista. */
    private void reconstruir() {
        int posicion = scrollLista != null ? scrollLista.getVerticalScrollBar().getValue() : 0;

        setContentPane(construir());
        recalcular();

        revalidate();
        repaint();

        SwingUtilities.invokeLater(() -> {
            if (scrollLista != null) {
                scrollLista.getVerticalScrollBar().setValue(posicion);
            }
        });
    }

}
