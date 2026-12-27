package co.fesc.watch;

import co.fesc.watch.core.Account;
import co.fesc.watch.core.AppService;
import co.fesc.watch.core.Fechas;
import co.fesc.watch.core.model.Alerta;
import co.fesc.watch.core.model.Course;
import co.fesc.watch.core.model.Item;
import co.fesc.watch.ui.BienvenidaDialog;
import co.fesc.watch.ui.LoginDialog;
import co.fesc.watch.ui.MainWindow;
import co.fesc.watch.ui.Theme;

import javax.swing.SwingUtilities;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/** Punto de entrada: ventana grafica por defecto, mas modos de consola para diagnostico. */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        boolean bandeja = false;
        boolean bienvenida = false;
        String modo = "--gui";
        for (String arg : args) {
            switch (arg) {
                case "--tray", "--bandeja" -> bandeja = true;
                case "--bienvenida" -> bienvenida = true;
                case "--probe", "--once", "--demo", "--reset", "--gui" -> modo = arg;
                default -> {
                }
            }
        }
        boolean oculto = bandeja;
        boolean conBienvenida = bienvenida;
        switch (modo) {
            case "--probe" -> probe();
            case "--once" -> once();
            case "--demo" -> demo(conBienvenida);
            case "--reset" -> {
                new AppService().forget();
                System.out.println("Sesion borrada. La proxima vez pedira usuario y contrasena.");
            }
            default -> gui(oculto);
        }
    }

    // ------------------------------------------------------------------ GUI

    /** Puerto local fijo: si ya esta ocupado, otra copia de la app esta abierta. */
    private static final int PUERTO_INSTANCIA = 47613;

    /**
     * true si esta es la unica copia; si no, le pide a la otra que se muestre.
     * El servidor queda escuchando para traer al frente la ventana cuando se abra otra copia.
     */
    private static boolean unicaInstancia() {
        try {
            java.net.ServerSocket servidor = new java.net.ServerSocket(
                    PUERTO_INSTANCIA, 5, java.net.InetAddress.getLoopbackAddress());
            Thread escucha = new Thread(() -> {
                while (true) {
                    try (java.net.Socket s = servidor.accept()) {
                        SwingUtilities.invokeLater(() -> {
                            for (java.awt.Frame f : java.awt.Frame.getFrames()) {
                                if (f instanceof MainWindow w && w.isDisplayable()) {
                                    w.mostrarVentana();
                                }
                            }
                        });
                    } catch (Exception ignorado) {
                        // una conexion fallida no debe tumbar la escucha
                    }
                }
            }, "instancia-unica");
            escucha.setDaemon(true);
            escucha.start();
            return true;
        } catch (java.io.IOException ocupado) {
            try (java.net.Socket s = new java.net.Socket(
                    java.net.InetAddress.getLoopbackAddress(), PUERTO_INSTANCIA)) {
                return false;
            } catch (java.io.IOException nadie) {
                return true; // el puerto lo usa otro programa: arrancamos igual
            }
        }
    }

    private static void gui(boolean soloBandeja) {
        if (!unicaInstancia()) {
            return;
        }
        AppService app = new AppService();
        Theme.install(app.state().temaOscuro());
        app.restore();

        SwingUtilities.invokeLater(() -> {
            if (app.account() == null || app.account().token() == null) {
                if (!app.state().bienvenidaVista()) {
                    BienvenidaDialog.show(null, "Entrar al aula");
                    app.state().bienvenidaVista(true);
                    app.state().save();
                }
                if (!LoginDialog.show(null, app)) {
                    System.exit(0);
                }
            }
            MainWindow ventana = new MainWindow(app);
            if (!soloBandeja || !co.fesc.watch.notify.TrayManager.isSupported()) {
                ventana.setVisible(true);
            }
        });
    }

    // ------------------------------------------------------------- consola

    /** Abre la ventana con datos de ejemplo, sin tocar el aula. Con --bienvenida muestra antes la primera vez. */
    private static void demo(boolean conBienvenida) {
        AppService app = new AppService();
        Theme.install(app.state().temaOscuro());
        SwingUtilities.invokeLater(() -> {
            if (conBienvenida) {
                BienvenidaDialog.show(null, "Empezar");
            }
            MainWindow ventana = new MainWindow(app, false);
            ventana.precargar(co.fesc.watch.ui.Demo.cursos(), co.fesc.watch.ui.Demo.items());
            ventana.setVisible(true);
        });
    }

    private static void probe() {
        AppService app = conectar();
        try {
            AppService.Result resultado = app.refresh();

            System.out.println();
            System.out.println("CUENTA  : " + app.account().fullName()
                    + "  (id " + app.account().userId() + ")");
            System.out.println("CURSOS  : " + resultado.courses().size());
            for (Course curso : resultado.courses()) {
                System.out.println("   · " + curso.shortName() + "  (id " + curso.id() + ")");
            }

            int tareas = 0;
            int examenes = 0;
            int material = 0;
            int foros = 0;
            int pendientes = 0;
            for (Item item : resultado.items()) {
                switch (item.kind()) {
                    case TAREA -> tareas++;
                    case EXAMEN -> examenes++;
                    case MATERIAL -> material++;
                    case FORO -> foros++;
                    default -> {
                    }
                }
                if (item.isPending()) {
                    pendientes++;
                }
            }

            System.out.println();
            System.out.println("ITEMS   : " + resultado.items().size()
                    + "  (tareas " + tareas + ", cuestionarios " + examenes
                    + ", material " + material + ", foros " + foros + ")");
            System.out.println("PENDIENTES: " + pendientes);

            long ahora = Instant.now().getEpochSecond();
            System.out.println();
            System.out.println("PROXIMOS VENCIMIENTOS");
            resultado.items().stream()
                    .filter(Item::isPending)
                    .filter(Item::hasDue)
                    .filter(item -> item.due() >= ahora)
                    .sorted((a, b) -> Long.compare(a.due(), b.due()))
                    .limit(10)
                    .forEach(item -> System.out.println("   " + Fechas.fechaHora(item.due())
                            + "  |  " + Fechas.relativo(item.due(), ahora)
                            + "  |  " + item.courseName() + "  |  " + item.title()));

            if (!resultado.alertas().isEmpty()) {
                System.out.println();
                System.out.println("ALERTAS");
                for (Alerta alerta : resultado.alertas()) {
                    System.out.println("   " + alerta.emoji() + " " + alerta.title()
                            + "  ->  " + alerta.body());
                }
            }
            System.out.println();
            System.out.println("Carpeta de datos: " + co.fesc.watch.core.AppData.dir());
        } catch (Exception e) {
            System.out.println("ERROR: " + e.getMessage());
            Throwable causa = e.getCause() != null ? e.getCause() : e;
            System.out.println("       " + causa.getClass().getSimpleName() + ": " + causa.getMessage());
        }
    }

    private static void once() {
        AppService app = conectar();
        try {
            AppService.Result resultado = app.refresh();
            System.out.println(Fechas.fechaHoraCompleta(Instant.now().getEpochSecond())
                    + "  |  " + resultado.items().size() + " elementos");
            if (resultado.alertas().isEmpty()) {
                System.out.println("Sin novedades.");
            } else {
                for (Alerta alerta : resultado.alertas()) {
                    System.out.println(alerta.emoji() + " " + alerta.title() + " :: " + alerta.body());
                }
            }
        } catch (Exception e) {
            System.out.println("ERROR: " + e.getMessage());
        }
    }

    private static AppService conectar() {
        AppService app = new AppService();
        Account cuenta = app.restore();
        if (cuenta != null && cuenta.token() != null) {
            return app;
        }
        System.out.println("No hay sesion guardada.");
        String usuario = leer("Usuario del aula: ");
        String clave = leer("Contrasena: ");
        try {
            app.login(usuario, clave);
        } catch (Exception e) {
            System.out.println("No pude entrar: " + e.getMessage());
            System.exit(1);
        }
        return app;
    }

    private static final BufferedReader ENTRADA =
            new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));

    private static String leer(String etiqueta) {
        System.out.print(etiqueta);
        try {
            String linea = ENTRADA.readLine();
            return linea == null ? "" : linea.trim();
        } catch (Exception e) {
            return "";
        }
    }
}
