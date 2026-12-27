package co.fesc.watch.core;

import co.fesc.watch.core.model.Alerta;
import co.fesc.watch.core.model.Course;
import co.fesc.watch.core.model.Item;
import co.fesc.watch.notify.Telegram;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Punto unico de entrada a los datos del aula. Lo usan la ventana y la linea de comandos. */
public final class AppService {

    public record Result(List<Course> courses, List<Item> items, List<Alerta> alertas, long fetchedAt) {
    }

    private final MoodleClient client;
    private final StateStore state = StateStore.load();
    private final CalendarioAcademico calendario = CalendarioAcademico.cargar();
    private Account account;
    private List<Course> courses = new ArrayList<>();

    public AppService() {
        this(new MoodleClient());
    }

    /** Otro cliente, solo para las pruebas. */
    AppService(MoodleClient client) {
        this.client = client;
    }

    public Account account() {
        return account;
    }

    public StateStore state() {
        return state;
    }

    public CalendarioAcademico calendario() {
        return calendario;
    }

    public List<Course> courses() {
        return List.copyOf(courses);
    }

    /** Recupera la sesion guardada (si existe) sin tocar la red. */
    public Account restore() {
        Account saved = Credentials.load();
        if (saved == null) {
            return null;
        }
        this.account = saved;
        this.client.useToken(saved.token());
        return saved;
    }

    public Account login(String user, String pass) throws IOException, MoodleException {
        Account fresh = client.login(user, pass);
        this.account = fresh;
        this.courses = new ArrayList<>();
        Credentials.save(fresh);
        return fresh;
    }

    /** Reintenta con las credenciales guardadas (token vencido o cambiado). Sin red lanza IOException. */
    public boolean relogin() throws IOException {
        if (account == null || account.pass() == null || account.pass().isBlank()) {
            return false;
        }
        try {
            login(account.user(), account.pass());
            return true;
        } catch (MoodleException e) {
            return false;
        }
    }

    public Result refresh() throws IOException, MoodleException {
        if (account == null) {
            throw new MoodleException("Sin sesion iniciada", "notoken");
        }
        long now = Instant.now().getEpochSecond();
        try {
            return fetch(now);
        } catch (MoodleException e) {
            if (e.isAuthError() && relogin()) {
                return fetch(now);
            }
            throw e;
        }
    }

    private Result fetch(long now) throws IOException, MoodleException {
        if (client.token() == null || client.token().isBlank()) {
            client.useToken(account.token());
        }
        // Se piden siempre: con la app abierta por semanas, los cursos nuevos deben aparecer solos.
        courses = new ArrayList<>(client.courses(account.userId()));
        List<Item> todos = client.fetchItems(courses, now);

        // Las alertas solo miran lo del semestre en curso: lo viejo no genera avisos.
        List<Item> vigentes = vigentes(courses, todos, Fechas.inicioSemestre());
        List<Item> vigentesMarcados = aplicarMarcas(vigentes);
        List<Alerta> alertas = new ArrayList<>(RuleEngine.diff(vigentesMarcados, state, now));
        alertas.addAll(RuleEngine.eventos(calendario.eventos(), state, now));
        alertas.sort(Alerta.POR_URGENCIA);
        state.save();

        Cache.Snapshot snapshot = new Cache.Snapshot(List.copyOf(courses), List.copyOf(todos), now);
        Cache.save(snapshot);

        return new Result(List.copyOf(courses), List.copyOf(todos), alertas, now);
    }

    /** Sin conexion: los vencimientos se siguen avisando con la ultima copia guardada. */
    public List<Alerta> avisosSinConexion() {
        long now = Instant.now().getEpochSecond();
        List<Alerta> alertas = new ArrayList<>();
        Cache.Snapshot copia = cached();
        if (copia != null && copia.courses() != null) {
            alertas.addAll(RuleEngine.porVencer(
                    aplicarMarcas(vigentes(copia.courses(), copia.items(), Fechas.inicioSemestre())), state, now));
        }
        alertas.addAll(RuleEngine.eventos(calendario.eventos(), state, now));
        alertas.sort(Alerta.POR_URGENCIA);
        state.save();
        return alertas;
    }

    public Cache.Snapshot cached() {
        return Cache.load();
    }

    /**
     * Descarta la basura de periodos anteriores. La referencia es, en orden:
     * la fecha de entrega, la ultima modificacion del archivo, o el inicio del
     * curso (para enlaces y foros que no traen fecha). Si todo eso es anterior
     * al 1 de enero del anio actual, el elemento no entra ni a la vista ni a las alertas.
     */
    /**
     * Descarta lo que pertenece a periodos anteriores al corte. La referencia es,
     * en orden: la fecha de entrega, la ultima modificacion del archivo, o el inicio
     * del curso (para enlaces y foros que no traen fecha).
     */
    public static List<Item> vigentes(List<Course> cursos, List<Item> items, long corte) {
        Map<Long, Long> inicioCurso = new HashMap<>();
        for (Course curso : cursos) {
            if (curso.startDate() > 0) {
                inicioCurso.put(curso.id(), curso.startDate());
            }
        }

        List<Item> vigentes = new ArrayList<>(items.size());
        for (Item item : items) {
            long referencia = item.due() > 0 ? item.due() : item.modified();
            if (referencia <= 0) {
                Long inicio = inicioCurso.get(item.courseId());
                referencia = inicio == null ? 0 : inicio;
            }
            if (referencia > 0 && referencia < corte) {
                continue;
            }
            vigentes.add(item);
        }
        return vigentes;
    }

    public void forget() {
        Telegram.olvidar();
        Credentials.clear();
        Cache.clear();
        state.clear();
        state.save();
        account = null;
        courses = new ArrayList<>();
    }

    // --------------------------------------------------------- marcas locales

    /** Aplica los "ya lo entregue" guardados a la lista que se va a mostrar. */
    public List<Item> aplicarMarcas(List<Item> items) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        List<Item> salida = new ArrayList<>(items.size());
        for (Item item : items) {
            StateStore.ItemState estado = state.get(item.uid());
            if (estado != null && estado.marcadoEntregado && item.isPending()) {
                salida.add(item.withSubmission(Boolean.TRUE, item.grade()));
            } else {
                salida.add(item);
            }
        }
        return salida;
    }

    /** true si se silencio a mano y el aula todavia no la registra como entregada. */
    public boolean marcadoAMano(Item crudo) {
        StateStore.ItemState estado = state.get(crudo.uid());
        return estado != null && estado.marcadoEntregado && crudo.isPending();
    }

    /** El usuario subio el trabajo por fuera del aula: se silencia. */
    public void marcarEntregado(Item item) {
        estado(item).marcadoEntregado = true;
        state.save();
    }

    public void desmarcarEntregado(Item item) {
        StateStore.ItemState estado = state.get(item.uid());
        if (estado != null) {
            estado.marcadoEntregado = false;
            state.save();
        }
    }

    private StateStore.ItemState estado(Item item) {
        StateStore.ItemState estado = state.get(item.uid());
        if (estado == null) {
            estado = new StateStore.ItemState();
            estado.firstSeen = Instant.now().getEpochSecond();
            state.put(item.uid(), estado);
        }
        return estado;
    }
}
