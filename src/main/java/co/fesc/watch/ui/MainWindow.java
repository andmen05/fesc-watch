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
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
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
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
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
import java.awt.GridBagLayout;
import java.awt.GridLayout;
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
    /** uid de lo que se marcó con "Ya la entregué". */
    private final java.util.Set<String> marcadas = new java.util.HashSet<>();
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
            }, this::abrir, dia -> mostrarDesdeBandeja(UiState.Vista.INICIO, ui.filtro, dia),
            () -> mostrarDesdeBandeja(UiState.Vista.TAREAS, UiState.Filtro.ATRASADAS, null),
            () -> {
                ui.calendario = UiState.Calendario.OFICIALES;
                mostrarDesdeBandeja(UiState.Vista.CALENDARIO, ui.filtro, null);
            }));
    private MiniCalendario calendarioMini;
    private JPanel lateral;
    private long corte = co.fesc.watch.core.Fechas.inicioSemestre();
    /** Por qué falló la última actualización; null si salió bien. */
    private String problema;
    private Timer reintento;

    private final Map<Long, Integer> indiceColor = new HashMap<>();

    private Sidebar sidebar;
    private final JPanel kpis = new JPanel(new GridLayout(1, 4, 10, 0));
    private final JPanel banner = new JPanel(new BorderLayout());
    /** Falla de conexión: visible en todas las secciones. */
    private final JPanel avisoConexion = new JPanel(new BorderLayout());
    /** Pestañas, filtros activos y herramientas de la sección abierta. */
    private final JPanel barra = new JPanel();
    private final JPanel tusAvisos = new JPanel(new BorderLayout());
    private TopBar top;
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
        // Con la red caída no hay que esperar los 20 minutos de la revisión normal.
        reintento = new Timer(2 * 60 * 1000, e -> refreshAsync());
        reintento.setRepeats(false);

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

        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                lateral.setVisible(ui.vista == UiState.Vista.INICIO && !ui.buscando()
                        && getWidth() >= ANCHO_CON_LATERAL);
            }
        });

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

        String nombre = nombre();
        sidebar = new Sidebar(ui, this::irA, id -> {
            ui.cursoSeleccionado = id;
            reconstruirCursos();
            renderLista();
        }, nombre, "Aula Virtual FESC");

        top = new TopBar(buscar, refrescar, estado,
                new TopBar.Acciones(this::mostrarAvisos, this::mostrarAjustes));

        JPanel derecha = new JPanel(new BorderLayout());
        derecha.setOpaque(false);
        derecha.add(top, BorderLayout.NORTH);
        derecha.add(centro(), BorderLayout.CENTER);

        raiz.add(sidebar, BorderLayout.WEST);
        raiz.add(derecha, BorderLayout.CENTER);
        return raiz;
    }

    private String nombre() {
        return app.account() != null && app.account().fullName() != null
                && !app.account().fullName().isBlank() ? app.account().fullName().trim() : "Estudiante";
    }

    private JComponent centro() {
        JPanel contenido = new JPanel(new BorderLayout());
        contenido.setOpaque(false);
        contenido.setBorder(new EmptyBorder(4, 24, 0, 24));

        kpis.setOpaque(false);
        banner.setOpaque(false);
        kpis.setAlignmentX(Component.LEFT_ALIGNMENT);
        banner.setAlignmentX(Component.LEFT_ALIGNMENT);
        // El espacio va dentro de cada bloque: si está oculto no deja hueco.
        banner.setBorder(new EmptyBorder(0, 0, 12, 0));
        kpis.setBorder(new EmptyBorder(0, 0, 14, 0));
        avisoConexion.setOpaque(false);
        avisoConexion.setAlignmentX(Component.LEFT_ALIGNMENT);
        avisoConexion.setBorder(new EmptyBorder(0, 0, 12, 0));
        barra.setOpaque(false);
        barra.setLayout(new BoxLayout(barra, BoxLayout.Y_AXIS));
        barra.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel cabecera = new JPanel();
        cabecera.setOpaque(false);
        cabecera.setLayout(new BoxLayout(cabecera, BoxLayout.Y_AXIS));
        cabecera.add(avisoConexion);
        cabecera.add(banner);
        cabecera.add(kpis);
        cabecera.add(barra);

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
        lateral = new JPanel(new BorderLayout());
        lateral.setOpaque(false);
        lateral.setBorder(new EmptyBorder(0, 14, 0, 0));
        tusAvisos.setOpaque(false);
        tusAvisos.setBorder(new EmptyBorder(12, 0, 0, 0));
        JPanel columna = new JPanel(new BorderLayout());
        columna.setOpaque(false);
        columna.add(calendarioMini, BorderLayout.NORTH);
        columna.add(tusAvisos, BorderLayout.CENTER);
        // En pantallas bajas la tarjeta de avisos quedaba cortada.
        JPanel fijo = new Sidebar.AnchoFijo();
        fijo.add(columna, BorderLayout.NORTH);
        JScrollPane scrollLateral = new JScrollPane(fijo);
        scrollLateral.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollLateral.setBorder(BorderFactory.createEmptyBorder());
        scrollLateral.setOpaque(false);
        scrollLateral.getViewport().setOpaque(false);
        lateral.add(scrollLateral, BorderLayout.CENTER);
        pintarTusAvisos();
        contenido.add(lateral, BorderLayout.EAST);
        return contenido;
    }

    /** Qué te avisa y dónde: es la razón de ser de la app, así que está a la vista. */
    private void pintarTusAvisos() {
        tusAvisos.removeAll();
        RoundedPanel tarjeta = new RoundedPanel().arco(14);
        tarjeta.setLayout(new BoxLayout(tarjeta, BoxLayout.Y_AXIS));
        tarjeta.setBorder(new EmptyBorder(12, 14, 12, 14));

        JLabel titulo = new JLabel("Tus avisos");
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 12.5f));
        titulo.setAlignmentX(LEFT_ALIGNMENT);
        tarjeta.add(titulo);
        tarjeta.add(Box.createVerticalStrut(6));
        boolean telegram = Telegram.activo();
        tarjeta.add(parrafo("Te aviso 48, 24, 6 y 1 h antes de cada entrega."));
        tarjeta.add(Box.createVerticalStrut(6));
        tarjeta.add(parrafo(telegram ? "Telegram está activo: te llegan aunque el PC esté apagado."
                : "En este PC llegan mientras la app esté abierta, aunque sea junto al reloj."));
        if (!telegram && Telegram.disponible()) {
            JButton activar = boton("Recibirlos en Telegram");
            activar.setAlignmentX(LEFT_ALIGNMENT);
            activar.addActionListener(e -> mostrarAjustes(activar));
            tarjeta.add(Box.createVerticalStrut(10));
            tarjeta.add(activar);
        }
        tusAvisos.add(tarjeta);
        tusAvisos.revalidate();
        tusAvisos.repaint();
    }

    private static JLabel parrafo(String texto) {
        JLabel l = new JLabel("<html><body style='width:160px'>" + texto + "</body></html>");
        l.setFont(l.getFont().deriveFont(11.5f));
        l.setForeground(Theme.textMuted());
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    /** Rehace la barra de la sección: pestañas a la izquierda, su herramienta a la derecha. */
    private void renderBarra() {
        Component foco = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        boolean teniaFoco = foco != null && SwingUtilities.isDescendingFrom(foco, barra);
        barra.removeAll();

        JPanel pestanas = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        pestanas.setOpaque(false);
        JPanel herramientas = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        herramientas.setOpaque(false);
        if (!ui.buscando()) {
            switch (ui.vista) {
                case TAREAS -> {
                    for (UiState.Filtro f : UiState.Filtro.values()) {
                        int n = switch (f) {
                            case PENDIENTES -> porEntregar(ui.cursoSeleccionado);
                            case ATRASADAS -> atrasadas(ui.cursoSeleccionado);
                            default -> 0;
                        };
                        pestanas.add(pestana(f.label + (n > 0 ? " (" + n + ")" : ""), f == ui.filtro,
                                () -> ui.filtro = f));
                    }
                    herramientas.add(botonAnio());
                }
                case CALENDARIO -> {
                    for (UiState.Calendario c : UiState.Calendario.values()) {
                        pestanas.add(pestana(c.label, c == ui.calendario, () -> ui.calendario = c));
                    }
                    JButton exportar = boton("Pasar a mi celular");
                    exportar.setToolTipText("Guarda un archivo .ics para iPhone, Google Calendar u Outlook");
                    exportar.addActionListener(e -> compartir());
                    herramientas.add(exportar);
                }
                case MATERIAL -> herramientas.add(botonAnio());
                case NOTAS -> {
                    JButton calculadora = boton("¿Cuánto necesito para pasar?");
                    calculadora.setToolTipText("Calculadora de notas (25/25/20/30)");
                    calculadora.addActionListener(e -> CalculadoraDialog.show(this));
                    herramientas.add(botonAnio());
                    herramientas.add(calculadora);
                }
                default -> {
                    // Inicio no tiene pestañas: solo muestra lo que viene
                }
            }
        }
        if (pestanas.getComponentCount() + herramientas.getComponentCount() > 0) {
            JPanel fila = new JPanel(new BorderLayout());
            fila.setOpaque(false);
            fila.add(pestanas, BorderLayout.CENTER);
            fila.add(herramientas, BorderLayout.EAST);
            agregarABarra(fila);
        }

        List<String> activos = new ArrayList<>();
        for (Course c : courses) {
            if (c.id() == ui.cursoSeleccionado) {
                activos.add(c.shortName());
            }
        }
        if (ui.vista == UiState.Vista.INICIO && ui.dia != null && !ui.buscando()) {
            activos.add(Fechas.dia(ui.dia.atStartOfDay(Fechas.ZONA).toEpochSecond()));
        }
        boolean oficiales = ui.vista == UiState.Vista.CALENDARIO && ui.calendario == UiState.Calendario.OFICIALES;
        if (!activos.isEmpty() && (!oficiales || ui.buscando())) {
            JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            fila.setOpaque(false);
            fila.add(new JLabel("Viendo solo: " + String.join("  ·  ", activos)));
            JButton quitar = boton("Ver todo");
            quitar.addActionListener(e -> {
                ui.cursoSeleccionado = -1;
                ui.dia = null;
                reconstruirCursos();
                renderLista();
            });
            fila.add(quitar);
            agregarABarra(fila);
        }
        barra.revalidate();
        barra.repaint();
        if (teniaFoco) {
            for (Component c : pestanas.getComponents()) {
                if (c instanceof JToggleButton b && b.isSelected()) {
                    b.requestFocusInWindow();
                }
            }
        }
    }

    private void agregarABarra(JPanel fila) {
        fila.setBorder(new EmptyBorder(0, 0, 10, 0));
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, fila.getPreferredSize().height));
        barra.add(fila);
    }

    private JToggleButton pestana(String texto, boolean activa, Runnable elegir) {
        JToggleButton b = new JToggleButton(texto, activa);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.putClientProperty("JButton.buttonType", "roundRect");
        b.addActionListener(e -> {
            elegir.run();
            renderLista();
        });
        return b;
    }

    private JButton botonAnio() {
        JButton b = boton(ui.verAnio ? "Solo semestre " + Fechas.etiquetaSemestre() : "Ver todo el año");
        b.setToolTipText("Incluir o quitar lo de antes de este semestre");
        b.addActionListener(e -> {
            ui.verAnio = !ui.verAnio;
            corte = ui.verAnio ? Fechas.inicioDelAnio() : Fechas.inicioSemestre();
            recalcular();
        });
        return b;
    }

    /** Cambia de sección (sidebar, atajos Ctrl+1…5, tarjetas de Inicio, avisos). */
    private void irA(UiState.Vista v) {
        ui.vista = v;
        ui.dia = null;
        if (ui.buscando()) {
            buscar.setText(""); // cambiar de sección termina la búsqueda
        }
        if (sidebar != null) {
            sidebar.seleccionar(v);
        }
        renderLista();
        if (scrollLista != null) {
            scrollLista.getVerticalScrollBar().setValue(0);
        }
    }

    private void irATareas(UiState.Filtro filtro) {
        ui.filtro = filtro;
        irA(UiState.Vista.TAREAS);
    }

    /** Campana: últimos avisos (se guardan entre sesiones), el más reciente arriba. */
    private void mostrarAvisos(JComponent ancla) {
        JPopupMenu menu = new JPopupMenu();
        List<co.fesc.watch.core.StateStore.Aviso> avisos = app.state().avisos();
        if (avisos.isEmpty()) {
            JMenuItem nada = new JMenuItem("Sin avisos todavía");
            nada.setEnabled(false);
            menu.add(nada);
        } else {
            for (int i = avisos.size() - 1; i >= 0 && i >= avisos.size() - 15; i--) {
                var aviso = avisos.get(i);
                String texto = aviso.texto();
                JMenuItem fila = new JMenuItem(texto.length() > 110 ? texto.substring(0, 109) + "…" : texto);
                fila.setToolTipText(aviso.url() == null ? null : "Abrir en el aula");
                fila.addActionListener(e -> {
                    if (aviso.url() != null) {
                        abrirEnlace(aviso.url());
                    } else {
                        irA(UiState.Vista.TAREAS);
                    }
                });
                menu.add(fila);
            }
        }
        menu.show(ancla, 0, ancla.getHeight());
    }

    /** Abre la ventana de ajustes. */
    private void mostrarAjustes(JComponent ancla) {
        new AjustesDialog(this, app.state(), this::cambiarTema, this::cerrarSesion,
                this::sincronizarTelegram).setVisible(true);
        pintarTusAvisos(); // pudo vincular o desvincular Telegram
    }

    private void cerrarSesion() {
        app.forget();
        reintento.stop();
        problema = null;
        fetchedAt = 0;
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
        items = filtrados;
        marcadas.clear();
        for (Item item : itemsCrudos) {
            if (app.marcadoAMano(item)) {
                marcadas.add(item.uid());
            }
        }
        reconstruirCursos();
        renderLista();
    }

    private void refreshAsync() {
        if (cargando) {
            return;
        }
        cargando = true;
        reintento.stop();
        refrescar.setEnabled(false);
        estado.setForeground(Theme.textMuted());
        estado.setText("Actualizando\u2026");
        if (fetchedAt == 0) {
            renderLista(); // primera vez: "Cargando", no "vas al dia"
        }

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
                    problema = null;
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
        boolean primeraFalla = problema == null;
        if (causa instanceof MoodleException me && me.isAuthError()) {
            if (LoginDialog.show(this, app)) {
                reconstruir();
                refreshAsync();
                return;
            }
            problema = "Tu sesión del aula ya no es válida";
            renderLista();
            return;
        }
        boolean sinRed = causa instanceof java.net.ConnectException
                || causa instanceof java.net.UnknownHostException
                || causa instanceof java.nio.channels.UnresolvedAddressException;
        problema = sinRed ? "Sin conexión a internet"
                : causa instanceof MoodleException ? "El aula rechazó una consulta de la app" : "El aula no responde";
        avisoConexion.setToolTipText(causa.getMessage()); // el detalle, para poder reportarlo
        renderLista();
        reintento.restart();
        if (primeraFalla) { // una vez por caída, no en cada reintento
            ToastQueue.enqueue("FESC Watch", problema, datosGuardados(), null, null);
        }
        alertar(app.avisosSinConexion());
    }

    private String haceCuanto() {
        long ahora = Instant.now().getEpochSecond();
        return Fechas.relativo(Math.min(fetchedAt, ahora - 1), ahora);
    }

    private String datosGuardados() {
        return fetchedAt > 0
                ? "Ves lo que guardé " + haceCuanto()
                        + ". Puede faltar algo nuevo; sigo intentando."
                : "Todavía no tengo tareas guardadas. Sigo intentando.";
    }

    private void renderConexion() {
        avisoConexion.removeAll();
        avisoConexion.setVisible(problema != null);
        if (problema == null) {
            return;
        }
        FilaColor tarjeta = new FilaColor(Theme.alerta(), 14, false);
        tarjeta.setLayout(new BorderLayout(14, 0));
        tarjeta.setBorder(new EmptyBorder(10, 16, 10, 14));
        JPanel textos = new JPanel(new GridLayout(2, 1, 0, 2));
        textos.setOpaque(false);
        JLabel titulo = new JLabel(problema);
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 13.5f));
        JLabel detalle = new JLabel(datosGuardados());
        detalle.setFont(detalle.getFont().deriveFont(11.5f));
        detalle.setForeground(Theme.textMuted());
        textos.add(titulo);
        textos.add(detalle);
        JButton otraVez = boton("Reintentar");
        otraVez.setEnabled(!cargando);
        otraVez.addActionListener(e -> {
            otraVez.setEnabled(false);
            refreshAsync();
        });
        JPanel este = new JPanel(new GridBagLayout());
        este.setOpaque(false);
        este.add(otraVez);
        tarjeta.add(textos, BorderLayout.CENTER);
        tarjeta.add(este, BorderLayout.EAST);
        avisoConexion.add(tarjeta);
        avisoConexion.setMaximumSize(new Dimension(Integer.MAX_VALUE, avisoConexion.getPreferredSize().height));
    }

    /** Las alertas llegan de la más urgente a la menos (Alerta.POR_URGENCIA). */
    private void alertar(List<Alerta> alertas) {
        if (alertas == null || alertas.isEmpty()) {
            return;
        }
        boolean silencio = enSilencio();
        int normales = 0;
        int resto = 0;
        boolean sono = false;

        for (Alerta alerta : alertas) {
            String url = alerta.item() != null ? alerta.item().url() : null;
            // La campana guarda todo, también lo que no se muestra en la esquina.
            app.state().registrarAviso(Fechas.fechaHora(Instant.now().getEpochSecond()) + "  ·  "
                    + alerta.title() + "  ·  " + alerta.body(), url == null || url.isBlank() ? null : url);

            // De noche no molestamos por material o foros; lo urgente si pasa.
            if (silencio && (alerta.kind() == Alerta.Kind.ACTUALIZADO
                    || alerta.kind() == Alerta.Kind.INFO)) {
                continue;
            }
            boolean urgente = alerta.esUrgente();
            if (!urgente && normales >= 4) {
                resto++;
                continue;
            }
            if (!urgente) {
                normales++;
            }
            String kicker = alerta.item() != null ? alerta.item().courseName() : "FESC Watch";
            String accion = url != null ? "Abrir" : null;
            Runnable run = accion != null ? () -> abrir(alerta.item()) : null;
            ToastQueue.enqueue(alerta.emoji() + "  " + kicker, alerta.title(), alerta.body(), accion, run);

            if (urgente && !sono) {
                sono = true;
                sonar();
                TrayManager.urgent(alerta.title(), alerta.body());
            }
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

        if (resto > 0) {
            ToastQueue.enqueue("FESC Watch", resto + (resto == 1 ? " aviso más" : " avisos más"),
                    "Están en la campana, arriba a la derecha.", "Abrir la app", this::mostrarVentana);
        }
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
            if (c.startDate() > 0 && c.startDate() < corte && porEntregar(c.id()) + atrasadas(c.id()) == 0
                    && !tieneVigentes(c.id())) {
                continue;
            }
            visibles.add(c);
            existe |= c.id() == ui.cursoSeleccionado;
        }
        if (!existe) {
            ui.cursoSeleccionado = -1;
        }
        sidebar.cursos(visibles, this::color, c -> porEntregar(c.id()));
        Map<UiState.Vista, Integer> contadores = new EnumMap<>(UiState.Vista.class);
        contadores.put(UiState.Vista.TAREAS, porEntregar(-1));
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

    /** Los números cuentan exactamente lo que se ve al pulsarlos. */
    private void renderKpis() {
        long ahora = Instant.now().getEpochSecond();
        int semana = 0;
        int material = 0;
        for (Item item : items) {
            if (!delCurso(item, ui.cursoSeleccionado)) {
                continue;
            }
            if (vieneEnSemana(item, ahora)) {
                semana++;
            }
            if (item.kind() == Item.Kind.MATERIAL && item.modified() >= ahora - 7 * 86_400L) {
                material++;
            }
        }

        kpis.removeAll();
        kpis.add(new KpiCard(String.valueOf(semana), "Próximos 7 días", Theme.AMBAR, () -> {
            ui.calendario = UiState.Calendario.SEMANA;
            irA(UiState.Vista.CALENDARIO);
        }));
        kpis.add(new KpiCard(String.valueOf(porEntregar(ui.cursoSeleccionado)), "Por entregar", Theme.texto(),
                () -> irATareas(UiState.Filtro.PENDIENTES)));
        kpis.add(new KpiCard(String.valueOf(atrasadas(ui.cursoSeleccionado)), "Atrasadas", Theme.ROJO,
                () -> irATareas(UiState.Filtro.ATRASADAS)));
        kpis.add(new KpiCard(String.valueOf(material), "Material nuevo", Theme.AZUL,
                () -> irA(UiState.Vista.MATERIAL)));
        kpis.revalidate();
        kpis.repaint();
    }

    /** Entrega pendiente o evento de hoy a dentro de 6 días: las mismas 7 columnas del calendario. */
    private static boolean vieneEnSemana(Item item, long ahora) {
        return (item.isPending() || item.kind() == Item.Kind.EVENTO)
                && item.due() >= ahora && item.due() < Fechas.inicioDelDia(ahora) + 7 * 86_400L;
    }

    /** Con menos ancho, el calendario lateral dejaría los títulos ilegibles. */
    private static final int ANCHO_CON_LATERAL = 1060;

    private static boolean delCurso(Item item, long curso) {
        return curso == -1 || item.courseId() == curso;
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
            // Un periodo ya abierto cuenta por su cierre: si no, un tramite de meses taparia todo.
            if (dias < 0) {
                dias = evento.diasParaFin(hoy);
            }
            boolean califica = dias <= (dinero ? 15 : 3);
            if (!califica) {
                continue;
            }
            long orden = dias;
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
            ui.calendario = UiState.Calendario.OFICIALES;
            irA(UiState.Vista.CALENDARIO);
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
        boolean buscando = ui.buscando();
        boolean inicio = ui.vista == UiState.Vista.INICIO && !buscando;
        kpis.setVisible(inicio);
        if (calendarioMini != null) {
            lateral.setVisible(inicio && getWidth() >= ANCHO_CON_LATERAL);
            calendarioMini.datos(diasConEntregas(), ui.dia);
        }
        if (inicio) {
            renderKpis();
            renderBanner();
        } else {
            banner.setVisible(false);
        }
        renderConexion();
        renderBarra();
        if (buscando) {
            top.seccion("Resultados", "Lo que coincide con «" + ui.busqueda.trim() + "» en todas las secciones");
        } else if (inicio) {
            top.seccion("Hola, " + nombre().split("\\s+")[0] + " 👋", resumenInicio(ahora));
        } else {
            top.seccion(ui.vista.label, ui.vista.pista);
        }

        if (!buscando && ui.vista == UiState.Vista.CALENDARIO) {
            List<Item> porVenir = baseFiltrada();
            porVenir.removeIf(i -> i.isDone() || i.due() < ahora);
            lista.add(switch (ui.calendario) {
                case SEMANA -> new SemanaPanel(porVenir, this::color, this::abrir);
                case MES -> new AgendaPanel(porVenir, app.calendario(), this::color, this::abrir, ahora);
                case OFICIALES -> new FechasPanel(app.calendario(), ahora);
            });
            ((JComponent) lista.getComponent(0)).setAlignmentX(Component.LEFT_ALIGNMENT);
        } else {
            renderTarjetas(ahora);
        }

        lista.revalidate();
        lista.repaint();
        actualizarEstado();
        TrayManager.setPending(porEntregar(-1) + atrasadas(-1));
        panelBandeja.actualizar();
    }

    private void renderTarjetas(long ahora) {
        List<Item> visibles = filtrados(ahora);
        if (visibles.isEmpty()) {
            lista.add(vacio(ahora));
        }
        String previo = null;
        for (Item item : visibles) {
            String grupo = grupo(item, ahora);
            if (grupo != null && !grupo.equals(previo)) {
                JLabel cabecera = new JLabel(grupo);
                cabecera.setFont(cabecera.getFont().deriveFont(Font.BOLD, 12f));
                cabecera.setForeground(grupo.equals("Hoy") ? Theme.ROJO : Theme.textMuted());
                cabecera.setBorder(new EmptyBorder(previo == null ? 0 : 8, 4, 7, 0));
                cabecera.setAlignmentX(Component.LEFT_ALIGNMENT);
                lista.add(cabecera);
                previo = grupo;
            }
            boolean marcada = marcadas.contains(item.uid());
            ItemCard tarjeta = new ItemCard(item, color(item.courseId()), ahora, marcada, () -> abrir(item),
                    () -> marcarEntregado(item, !marcada));
            tarjeta.setAlignmentX(Component.LEFT_ALIGNMENT);
            tarjeta.setMaximumSize(new Dimension(Integer.MAX_VALUE, tarjeta.getPreferredSize().height));
            lista.add(tarjeta);
            lista.add(Box.createVerticalStrut(9));
        }
        if (ui.vista == UiState.Vista.INICIO && !ui.buscando() && ui.dia == null && !visibles.isEmpty()) {
            long mostradas = visibles.stream().filter(Item::isPending).count();
            int total = porEntregar(ui.cursoSeleccionado);
            if (total > mostradas) {
                JButton todas = boton("Ver las " + total + " tareas por entregar");
                todas.setAlignmentX(Component.LEFT_ALIGNMENT);
                todas.addActionListener(e -> irATareas(UiState.Filtro.PENDIENTES));
                lista.add(todas);
            }
        }
    }

    /** Título del grupo de una tarjeta, o null si la lista no se agrupa. */
    private String grupo(Item item, long ahora) {
        if (ui.buscando()) {
            return null;
        }
        return switch (ui.vista) {
            case NOTAS -> item.courseName();
            case INICIO -> ui.dia != null ? null : grupoFecha(item, ahora);
            case TAREAS -> ui.filtro == UiState.Filtro.PENDIENTES ? grupoFecha(item, ahora) : null;
            default -> null;
        };
    }

    private static String grupoFecha(Item item, long ahora) {
        if (!item.hasDue()) {
            return "Sin fecha de entrega";
        }
        long dias = java.time.temporal.ChronoUnit.DAYS.between(
                Fechas.zdt(ahora).toLocalDate(), Fechas.zdt(item.due()).toLocalDate());
        return dias <= 0 ? "Hoy" : dias == 1 ? "Mañana" : dias < 7 ? "Próximos 7 días" : "Más adelante";
    }

    /** La app en una frase: cuánto viene y qué es lo primero. */
    private String resumenInicio(long ahora) {
        if (fetchedAt == 0) {
            return "Aquí verás lo que tienes que entregar, antes de que venza";
        }
        List<Item> semana = new ArrayList<>(items);
        semana.removeIf(i -> !i.isPending() || !vieneEnSemana(i, ahora) || !delCurso(i, ui.cursoSeleccionado));
        if (semana.isEmpty()) {
            return "No tienes entregas en los próximos 7 días";
        }
        long primera = semana.stream().mapToLong(Item::due).min().orElse(ahora);
        return (semana.size() == 1 ? "Tienes 1 entrega en los próximos 7 días: vence "
                : "Tienes " + semana.size() + " entregas en los próximos 7 días; la primera vence ")
                + Fechas.relativo(primera, ahora);
    }

    private JComponent vacio(long ahora) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(48, 0, 0, 0));
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 220));

        // Sin datos no se puede decir "vas al día": sería mentira.
        String mensaje;
        if (fetchedAt == 0) {
            mensaje = problema != null ? "Aún no pude traer tus tareas del aula."
                    : cargando ? "Trayendo tus tareas del aula…" : "Todavía no hay datos del aula.";
        } else if (ui.buscando()) {
            mensaje = "No encontré nada con «" + ui.busqueda.trim() + "».";
        } else {
            mensaje = switch (ui.vista) {
                case INICIO -> ui.dia != null ? "Nada para ese día." : "Nada en los próximos 7 días.";
                case TAREAS -> switch (ui.filtro) {
                    case PENDIENTES -> "No tienes nada por entregar.";
                    case ATRASADAS -> "No tienes nada atrasado.";
                    case ENTREGADAS -> "Aún no hay entregas registradas.";
                    case TODAS -> "Aún no hay tareas en el aula.";
                };
                case MATERIAL -> "Aún no hay material publicado.";
                case NOTAS -> "Aún no hay notas publicadas.";
                case CALENDARIO -> "";
            };
        }
        JLabel texto = new JLabel(mensaje);
        texto.setFont(texto.getFont().deriveFont(Font.BOLD, 14f));
        texto.setForeground(Theme.textMuted());
        texto.setAlignmentX(Component.CENTER_ALIGNMENT);
        panel.add(texto);

        if (ui.vista == UiState.Vista.INICIO && !ui.buscando() && ui.dia == null) {
            int total = porEntregar(ui.cursoSeleccionado);
            if (total > 0) {
                JButton ver = boton(total == 1 ? "Ver 1 tarea para más adelante" : "Ver " + total + " tareas para más adelante");
                ver.setAlignmentX(Component.CENTER_ALIGNMENT);
                ver.addActionListener(e -> irATareas(UiState.Filtro.PENDIENTES));
                panel.add(Box.createVerticalStrut(10));
                panel.add(ver);
            }
        }
        return panel;
    }

    private static final Comparator<Item> POR_FECHA =
            Comparator.comparingLong(item -> item.hasDue() ? item.due() : Long.MAX_VALUE);

    private List<Item> filtrados(long ahora) {
        List<Item> base = baseFiltrada();
        if (ui.buscando()) {
            base.sort(Comparator.comparing((Item i) -> !i.isPending()).thenComparing(POR_FECHA));
            return base;
        }
        switch (ui.vista) {
            case INICIO -> {
                base.removeIf(item -> ui.dia != null
                        ? !item.hasDue() || !Fechas.zdt(item.due()).toLocalDate().equals(ui.dia)
                        : !vieneEnSemana(item, ahora));
                base.sort(POR_FECHA);
            }
            case MATERIAL -> {
                base.removeIf(item -> item.kind() != Item.Kind.MATERIAL && item.kind() != Item.Kind.FORO);
                base.sort(Comparator.comparingLong(Item::modified).reversed());
            }
            case NOTAS -> {
                base.removeIf(item -> !item.isGraded());
                base.sort(Comparator.comparing(Item::courseName));
            }
            case CALENDARIO -> {
                // Filtra dentro de su propio panel.
            }
            case TAREAS -> {
                switch (ui.filtro) {
                    case PENDIENTES -> {
                        base.removeIf(item -> !porEntregar(item, ahora));
                        base.sort(POR_FECHA);
                    }
                    case ATRASADAS -> {
                        base.removeIf(item -> !atrasada(item, ahora));
                        base.sort(POR_FECHA.reversed());
                    }
                    case ENTREGADAS -> {
                        base.removeIf(item -> !item.isDone());
                        base.sort(Comparator.comparingLong(Item::due).reversed());
                    }
                    case TODAS -> {
                        base.removeIf(item -> item.kind() == Item.Kind.MATERIAL || item.kind() == Item.Kind.FORO);
                        base.sort(POR_FECHA);
                    }
                }
            }
        }
        return base;
    }

    /** Días (zona Bogotá) con entregas pendientes del curso/búsqueda actuales. */
    private java.util.Set<java.time.LocalDate> diasConEntregas() {
        java.util.Set<java.time.LocalDate> dias = new java.util.HashSet<>();
        for (Item item : baseFiltrada()) {
            if ((item.isPending() || item.kind() == Item.Kind.EVENTO) && item.hasDue()) {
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
        String q = plano(ui.busqueda.trim());
        return contiene(item.title(), q)
                || contiene(item.courseName(), q)
                || contiene(item.section(), q)
                || contiene(item.kind().label(), q);
    }

    private static boolean contiene(String valor, String q) {
        return valor != null && plano(valor).contains(q);
    }

    /** Minúsculas y sin tildes: "calculo" encuentra "Cálculo". */
    private static String plano(String valor) {
        return java.text.Normalizer.normalize(valor, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private void actualizarEstado() {
        if (cargando) {
            return; // sigue diciendo "Actualizando…"
        }
        estado.setForeground(problema != null ? Theme.alerta() : Theme.textMuted());
        estado.setText(fetchedAt > 0 ? "Actualizado " + haceCuanto()
                : "Sin datos todavía");
    }

    /** Pendiente y todavía a tiempo (o sin fecha). */
    private static boolean porEntregar(Item item, long ahora) {
        return item.isPending() && !atrasada(item, ahora);
    }

    private static boolean atrasada(Item item, long ahora) {
        return item.isPending() && item.hasDue() && item.due() < ahora;
    }

    /** curso -1 = todos. */
    private int porEntregar(long curso) {
        long ahora = Instant.now().getEpochSecond();
        return (int) items.stream().filter(i -> delCurso(i, curso) && porEntregar(i, ahora)).count();
    }

    private int atrasadas(long curso) {
        long ahora = Instant.now().getEpochSecond();
        return (int) items.stream().filter(i -> delCurso(i, curso) && atrasada(i, ahora)).count();
    }

    private Color color(long courseId) {
        Integer indice = indiceColor.get(courseId);
        return Theme.courseColor(courseId, indice == null ? -1 : indice);
    }

    // --------------------------------------------------------------- acciones

    private void abrir(Item item) {
        if (item.url() != null && !item.url().isBlank()) {
            abrirEnlace(item.url());
        }
    }

    private void abrirEnlace(String url) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(URI.create(url));
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "No pude abrir el enlace:\n" + url);
        }
    }

    private void marcarEntregado(Item item, boolean entregada) {
        cambiarMarca(item, entregada);
        ToastQueue.enqueue("FESC Watch", entregada ? "Marcada como entregada" : "De vuelta en Por entregar",
                item.courseName() + ": " + item.title(), "Deshacer", () -> cambiarMarca(item, !entregada));
    }

    private void cambiarMarca(Item item, boolean entregada) {
        if (entregada) {
            app.marcarEntregado(item);
        } else {
            app.desmarcarEntregado(item);
        }
        recalcular();
        sincronizarTelegram();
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
        ToastQueue.enqueue("Resumen semanal", "Tu semana en FESC", resumen, "Ver mi semana", () -> {
            ui.calendario = UiState.Calendario.SEMANA;
            irA(UiState.Vista.CALENDARIO);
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
                    texto.append(" y ").append(entregas - nombres.size()).append(" más");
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
                    "Todavía no hay fechas para exportar.", "Pasar a mi celular",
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
                            + "(matrícula, previos, exámenes finales).\n"
                            + "Envíatelo por correo y ábrelo en el celular.\n"
                            + "En iPhone toca \"Agregar todo\".",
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
        renderLista(); // los "en 4 h" pudieron envejecer mientras estaba en la bandeja
        setVisible(true);
        setExtendedState(getExtendedState() & ~JFrame.ICONIFIED);
        toFront();
        requestFocus();
    }

    /** Cambia de tema y reconstruye la ventana para que el fondo tambien cambie. */
    private void cambiarTema() {
        Theme.toggle();
        app.state().temaOscuro(Theme.isDark());
        app.state().save();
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
