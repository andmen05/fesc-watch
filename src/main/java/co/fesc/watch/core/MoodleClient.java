package co.fesc.watch.core;

import co.fesc.watch.core.model.Course;
import co.fesc.watch.core.model.Item;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Cliente de la API de Moodle (servicio movil). Autentica contra /login/token.php y
 * consume /webservice/rest/server.php.
 */
public final class MoodleClient {

    public static final String BASE = "https://www.virtual.fesc.edu.co/moodle";
    public static final String SERVICE = "moodle_mobile_app";

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    /** Moodle rechaza la consulta entera si se piden mas eventos por pagina. */
    private static final int MAX_EVENTOS = 50;

    private final String base;
    private String token;

    public MoodleClient() {
        this(BASE);
    }

    /** Otra direccion, solo para las pruebas. */
    MoodleClient(String base) {
        this.base = base;
    }

    public String token() {
        return token;
    }

    public void useToken(String value) {
        this.token = value;
    }

    // ------------------------------------------------------------------ login

    public Account login(String user, String pass) throws IOException, MoodleException {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("username", user);
        fields.put("password", pass);
        fields.put("service", SERVICE);

        JsonElement raw = postRaw(base + "/login/token.php", form(fields));
        if (!raw.isJsonObject()) {
            throw new IOException("Respuesta inesperada del servidor de autenticacion.");
        }
        JsonObject obj = raw.getAsJsonObject();
        if (obj.has("error")) {
            throw new MoodleException(text(obj, "error"), text(obj, "errorcode"));
        }
        String newToken = text(obj, "token");
        if (newToken == null || newToken.isBlank()) {
            throw new IOException("El aula no devolvio un token de acceso.");
        }
        this.token = newToken;

        JsonObject info = callObject("core_webservice_get_site_info", Map.of());
        long userId = lng(info, "userid");
        String fullName = text(info, "fullname");
        if (fullName == null || fullName.isBlank()) {
            fullName = user;
        }
        return new Account(user, pass, newToken, userId, fullName);
    }

    public JsonObject siteInfo() throws IOException, MoodleException {
        return callObject("core_webservice_get_site_info", Map.of());
    }

    // ----------------------------------------------------------------- cursos

    public List<Course> courses(long userId) throws IOException, MoodleException {
        List<Course> list = new ArrayList<>();
        for (JsonElement el : callArray("core_enrol_get_users_courses",
                Map.of("userid", String.valueOf(userId)))) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject c = el.getAsJsonObject();
            String shortName = firstNonBlank(text(c, "shortname"), text(c, "displayname"),
                    text(c, "fullname"), "Curso");
            String fullName = firstNonBlank(text(c, "fullname"), shortName);
            list.add(new Course(lng(c, "id"), fullName, shortName, lng(c, "startdate")));
        }
        list.sort((a, b) -> a.shortName().compareToIgnoreCase(b.shortName()));
        return list;
    }

    // ------------------------------------------------------------- contenido

    /**
     * Descarga todo el inventario del aula: material, foros, tareas, cuestionarios y
     * eventos del calendario. Si se cae la red o la sesion a mitad de camino falla entero:
     * una lista incompleta se confundiria con "no tienes nada pendiente".
     */
    public List<Item> fetchItems(List<Course> courses, long now) throws IOException, MoodleException {
        List<Item> out = new ArrayList<>();
        Set<String> moduleKeys = new HashSet<>();

        fetchContents(courses, out, moduleKeys);
        fetchAssignments(courses, out);
        fetchCalendar(courses, out, moduleKeys, now);

        return out;
    }

    private void fetchContents(List<Course> courses, List<Item> out, Set<String> moduleKeys)
            throws IOException, MoodleException {
        for (Course c : courses) {
            if (c.isAll()) {
                continue;
            }
            JsonElement el;
            try {
                el = call("core_course_get_contents", Map.of("courseid", String.valueOf(c.id())));
            } catch (MoodleException e) {
                if (e.isTokenInvalid()) {
                    throw e;
                }
                continue; // curso sin acceso o sin contenido
            }
            if (!el.isJsonArray()) {
                continue;
            }
            for (JsonElement sectionEl : el.getAsJsonArray()) {
                if (!sectionEl.isJsonObject()) {
                    continue;
                }
                JsonObject section = sectionEl.getAsJsonObject();
                String sectionName = text(section, "name");
                for (JsonElement moduleEl : arr(section, "modules")) {
                    if (!moduleEl.isJsonObject()) {
                        continue;
                    }
                    JsonObject m = moduleEl.getAsJsonObject();
                    String mod = text(m, "modname");
                    if (mod == null || "label".equals(mod)) {
                        continue;
                    }
                    long cmid = lng(m, "id");
                    long instance = lng(m, "instance");

                    // las tareas salen de su API especifica; los cuestionarios, del calendario
                    if ("assign".equals(mod) || "quiz".equals(mod)) {
                        continue;
                    }
                    moduleKeys.add(mod + ":" + instance);

                    JsonArray files = arr(m, "contents");
                    String detail = null;
                    long size = 0;
                    long modified = 0;
                    if (files.size() > 0 && files.get(0).isJsonObject()) {
                        JsonObject first = files.get(0).getAsJsonObject();
                        detail = text(first, "filename");
                        size = lng(first, "filesize");
                    }
                    for (JsonElement fileEl : files) {
                        if (fileEl.isJsonObject()) {
                            modified = Math.max(modified, lng(fileEl.getAsJsonObject(), "timemodified"));
                        }
                    }
                    if (files.size() > 1) {
                        detail = (detail == null ? "" : detail + " +") + (files.size() - 1) + " archivo(s)";
                    }

                    long due = 0;
                    long open = 0;
                    for (JsonElement dateEl : arr(m, "dates")) {
                        if (!dateEl.isJsonObject()) {
                            continue;
                        }
                        JsonObject d = dateEl.getAsJsonObject();
                        String label = lower(text(d, "label"));
                        long ts = lng(d, "timestamp");
                        if (ts <= 0) {
                            continue;
                        }
                        if (label.contains("cierr") || label.contains("vence")
                                || label.contains("entrega") || label.contains("finaliz")) {
                            due = Math.max(due, ts);
                        } else if (label.contains("abre") || label.contains("apertura")
                                || label.contains("inicia") || label.contains("inicio")) {
                            open = (open == 0) ? ts : Math.min(open, ts);
                        }
                    }

                    Item.Kind kind = switch (mod) {
                        case "forum" -> Item.Kind.FORO;
                        case "url" -> Item.Kind.MATERIAL;
                        default -> Item.Kind.MATERIAL;
                    };

                    out.add(new Item(kind, c.id(), c.shortName(), sectionName, cmid, instance,
                            safe(text(m, "name")), text(m, "url"), due, 0, open, modified,
                            null, null, detail, size));
                }
            }
        }
    }

    private void fetchAssignments(List<Course> courses, List<Item> out) throws IOException, MoodleException {
        Map<String, String> params = new LinkedHashMap<>();
        int index = 0;
        for (Course c : courses) {
            if (!c.isAll()) {
                params.put("courseids[" + (index++) + "]", String.valueOf(c.id()));
            }
        }
        if (params.isEmpty()) {
            return;
        }
        JsonObject response;
        try {
            response = callObject("mod_assign_get_assignments", params);
        } catch (MoodleException e) {
            if (!e.isFunctionUnavailable()) {
                throw e;
            }
            return; // el aula no ofrece esta consulta
        }

        for (JsonElement courseEl : arr(response, "courses")) {
            if (!courseEl.isJsonObject()) {
                continue;
            }
            JsonObject co = courseEl.getAsJsonObject();
            long courseId = lng(co, "id");
            String courseName = firstNonBlank(text(co, "shortname"), text(co, "fullname"), "Curso");

            for (JsonElement assignEl : arr(co, "assignments")) {
                if (!assignEl.isJsonObject()) {
                    continue;
                }
                JsonObject a = assignEl.getAsJsonObject();
                long assignId = lng(a, "id");
                long cmid = lng(a, "cmid");
                Boolean submitted = Boolean.FALSE;
                String grade = null;
                try {
                    JsonObject status = callObject("mod_assign_get_submission_status",
                            Map.of("assignid", String.valueOf(assignId)));
                    submitted = extractSubmitted(status);
                    grade = extractGrade(status);
                } catch (MoodleException e) {
                    if (e.isTokenInvalid()) {
                        throw e;
                    }
                    // sin permiso para ver el estado: se muestra como pendiente
                }

                String url = BASE + "/mod/assign/view.php?id=" + cmid;
                out.add(new Item(Item.Kind.TAREA, courseId, courseName, null, cmid, assignId,
                        safe(text(a, "name")), url,
                        lng(a, "duedate"), lng(a, "cutoffdate"), lng(a, "allowsubmissionsfromdate"),
                        0, submitted, grade, null, 0));
            }
        }
    }

    private void fetchCalendar(List<Course> courses, List<Item> out, Set<String> moduleKeys, long now)
            throws IOException, MoodleException {
        List<JsonElement> eventos = new ArrayList<>();
        long ultimo = 0;
        while (true) {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("timesortfrom", String.valueOf(now - 7L * 86_400L));
            params.put("timesortto", String.valueOf(now + 120L * 86_400L));
            params.put("limitnum", String.valueOf(MAX_EVENTOS));
            if (ultimo > 0) {
                params.put("aftereventid", String.valueOf(ultimo));
            }

            JsonArray pagina;
            try {
                pagina = arr(callObject("core_calendar_get_action_events_by_timesort", params), "events");
            } catch (MoodleException e) {
                if (!e.isFunctionUnavailable()) {
                    throw e;
                }
                return; // el aula no ofrece esta consulta
            }
            pagina.forEach(eventos::add);
            if (pagina.size() < MAX_EVENTOS) {
                break;
            }
            long id = lng(pagina.get(pagina.size() - 1).getAsJsonObject(), "id");
            if (id <= 0 || id == ultimo) {
                break; // sin avance: evita repetir la misma pagina para siempre
            }
            ultimo = id;
        }

        for (JsonElement eventEl : eventos) {
            if (!eventEl.isJsonObject()) {
                continue;
            }
            JsonObject e = eventEl.getAsJsonObject();
            String module = text(e, "modulename");
            long instance = lng(e, "instance");

            if ("assign".equals(module)) {
                continue; // ya vienen de mod_assign_get_assignments
            }
            if (module != null && moduleKeys.contains(module + ":" + instance)) {
                continue; // ya viene de core_course_get_contents
            }

            long courseId = lng(e, "courseid");
            String courseName = null;
            JsonObject course = obj(e, "course");
            if (course != null) {
                courseName = firstNonBlank(text(course, "shortname"), text(course, "fullname"));
            }
            if (courseName == null) {
                courseName = shortNameOf(courses, courseId);
            }

            Item.Kind kind = "quiz".equals(module) ? Item.Kind.EXAMEN : Item.Kind.EVENTO;
            long start = lng(e, "timesort");
            long end = lng(e, "timeend");

            out.add(new Item(kind, courseId, courseName, null, 0, lng(e, "id"),
                    safe(text(e, "name")), text(e, "url"), start, end, 0,
                    lng(e, "timemodified"), null, null, null, 0));
        }
    }

    // ------------------------------------------------------------------ utils

    private JsonElement call(String function, Map<String, String> params) throws IOException, MoodleException {
        if (token == null || token.isBlank()) {
            throw new MoodleException("Sesion no iniciada", "notoken");
        }
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("wstoken", token);
        fields.put("wsfunction", function);
        fields.put("moodlewsrestformat", "json");
        fields.putAll(params);

        JsonElement result = postRaw(base + "/webservice/rest/server.php", form(fields));
        if (result.isJsonObject()) {
            JsonObject obj = result.getAsJsonObject();
            if (obj.has("exception")) {
                throw new MoodleException(
                        firstNonBlank(text(obj, "message"), text(obj, "exception"), "Error del aula"),
                        text(obj, "errorcode"));
            }
        }
        return result;
    }

    private JsonObject callObject(String function, Map<String, String> params)
            throws IOException, MoodleException {
        JsonElement el = call(function, params);
        return el.isJsonObject() ? el.getAsJsonObject() : new JsonObject();
    }

    private JsonArray callArray(String function, Map<String, String> params)
            throws IOException, MoodleException {
        JsonElement el = call(function, params);
        return el.isJsonArray() ? el.getAsJsonArray() : new JsonArray();
    }

    private JsonElement postRaw(String url, String body) throws IOException, MoodleException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .header("User-Agent", "FescWatch/1.0 (+aula virtual FESC)")
                .timeout(Duration.ofSeconds(45))
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Consulta interrumpida", e);
        }

        String text = response.body() == null ? "" : response.body().trim();
        if (text.isEmpty()) {
            throw new IOException("El servidor respondio vacio (HTTP " + response.statusCode() + ").");
        }
        try {
            return JsonParser.parseString(text);
        } catch (JsonParseException e) {
            throw new IOException("El aula no devolvio datos validos (HTTP " + response.statusCode()
                    + "). Puede estar en mantenimiento o bloqueando el acceso.");
        }
    }

    private static String form(Map<String, String> fields) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : fields.entrySet()) {
            if (entry.getValue() == null) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
                    .append('=')
                    .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
        }
        return sb.toString();
    }

    private static Boolean extractSubmitted(JsonObject status) {
        JsonObject lastAttempt = obj(status, "lastattempt");
        if (lastAttempt != null) {
            JsonObject submission = obj(lastAttempt, "submission");
            if (submission != null) {
                String value = text(submission, "status");
                if (value != null) {
                    return "submitted".equals(value);
                }
            }
        }
        return Boolean.FALSE;
    }

    private static String extractGrade(JsonObject status) {
        JsonObject feedback = obj(status, "feedback");
        if (feedback == null) {
            return null;
        }
        JsonObject grade = obj(feedback, "grade");
        if (grade == null) {
            return null;
        }
        String value = firstNonBlank(text(grade, "formattedgrade"), text(grade, "grade"));
        if (value == null || value.isBlank() || "-".equals(value)) {
            return null;
        }
        return value;
    }

    private static String shortNameOf(List<Course> courses, long courseId) {
        for (Course c : courses) {
            if (c.id() == courseId) {
                return c.shortName();
            }
        }
        return "Curso";
    }

    private static String safe(String value) {
        return value == null || value.isBlank() ? "(sin titulo)" : value;
    }

    private static String lower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    // ------------------------------------------------------- accesores JSON

    private static String text(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return null;
        }
        try {
            return el.getAsString();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static long lng(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return 0L;
        }
        try {
            return el.getAsLong();
        } catch (RuntimeException e) {
            return 0L;
        }
    }

    private static JsonObject obj(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonObject()) ? el.getAsJsonObject() : null;
    }

    private static JsonArray arr(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        return (el != null && el.isJsonArray()) ? el.getAsJsonArray() : new JsonArray();
    }
}
