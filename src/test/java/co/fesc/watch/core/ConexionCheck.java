package co.fesc.watch.core;

import co.fesc.watch.core.model.Course;
import co.fesc.watch.core.model.Item;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Self-check: una consulta que falla nunca se confunde con "no hay tareas". Correr con java -ea. */
public final class ConexionCheck {

    private static final List<Course> CURSOS = List.of(new Course(1, "Curso", "Curso"));
    /** Función que falla y cómo; lo demás responde bien. */
    private static volatile String falla = "";
    private static volatile String respuesta = "";
    private static volatile int cuestionarios = 1;

    public static void main(String[] args) throws Exception {
        HttpServer aula = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        aula.createContext("/", peticion -> {
            String cuerpo = new String(peticion.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String funcion = cuerpo.replaceAll(".*wsfunction=([a-z_]+).*", "$1");
            byte[] salida = (funcion.equals(falla) ? respuesta : normal(funcion, cuerpo)).getBytes(StandardCharsets.UTF_8);
            peticion.sendResponseHeaders(200, salida.length);
            peticion.getResponseBody().write(salida);
            peticion.close();
        });
        aula.start();
        MoodleClient cliente = new MoodleClient("http://127.0.0.1:" + aula.getAddress().getPort());
        cliente.useToken("prueba");
        try {
            List<Item> items = cliente.fetchItems(CURSOS, 1_000);
            assert items.stream().map(i -> i.kind().name()).toList().equals(List.of("MATERIAL", "TAREA", "EXAMEN"))
                    : items;

            for (int total : new int[]{50, 120}) { // varias páginas, y una justa
                cuestionarios = total;
                assert cliente.fetchItems(CURSOS, 1_000).size() == total + 2 : total;
            }
            cuestionarios = 1;

            String[] funciones = {"core_course_get_contents", "mod_assign_get_assignments",
                    "mod_assign_get_submission_status", "core_calendar_get_action_events_by_timesort"};
            for (String f : funciones) {
                fallar(f, "<html>En mantenimiento</html>");
                assert error(cliente) instanceof IOException : f;
                fallar(f, "{\"exception\":\"x\",\"errorcode\":\"invalidtoken\",\"message\":\"x\"}");
                assert error(cliente) instanceof MoodleException e && e.isAuthError() : f;
            }

            // Un curso cerrado no debe tumbar los demás.
            fallar("core_course_get_contents", "{\"exception\":\"x\",\"errorcode\":\"requireloginerror\"}");
            assert cliente.fetchItems(CURSOS, 1_000).size() == 2;
        } finally {
            aula.stop(0);
        }
        assert error(cliente) instanceof IOException : "sin red";
        System.out.println("ConexionCheck OK");
    }

    private static void fallar(String funcion, String con) {
        falla = funcion;
        respuesta = con;
    }

    private static Exception error(MoodleClient cliente) {
        try {
            cliente.fetchItems(CURSOS, 1_000);
            return null;
        } catch (IOException | MoodleException e) {
            return e;
        }
    }

    private static int parametro(String cuerpo, String nombre) {
        var m = java.util.regex.Pattern.compile("(?:^|&)" + nombre + "=(\\d+)").matcher(cuerpo);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    /** Como el aula real: rechaza más de 50 por página y sigue después de aftereventid. */
    private static String calendario(String cuerpo) {
        int limite = parametro(cuerpo, "limitnum");
        if (limite < 1 || limite > 50) {
            return "{\"exception\":\"x\",\"errorcode\":\"x\",\"message\":\"Limit must be between 1 and 50\"}";
        }
        int desde = parametro(cuerpo, "aftereventid") + 1;
        return "{\"events\":[" + java.util.stream.IntStream.rangeClosed(desde, Math.min(cuestionarios, desde + limite - 1))
                .mapToObj(id -> "{\"id\":" + id + ",\"modulename\":\"quiz\",\"instance\":7,\"courseid\":1,"
                        + "\"name\":\"Quiz\",\"timesort\":6000}")
                .collect(java.util.stream.Collectors.joining(",")) + "]}";
    }

    private static String normal(String funcion, String cuerpo) {
        return switch (funcion) {
            // el cuestionario tiene instancia 7 y el evento usa 7 como cmid: no debe perderse
            case "core_course_get_contents" -> """
                    [{"name":"Unidad 1","modules":[
                      {"id":5,"instance":5,"modname":"resource","name":"Guia"},
                      {"id":7,"instance":7,"modname":"quiz","name":"Quiz"}]}]""";
            case "mod_assign_get_assignments" -> """
                    {"courses":[{"id":1,"shortname":"Curso","assignments":[
                      {"id":3,"cmid":6,"name":"Taller","duedate":5000}]}]}""";
            case "core_calendar_get_action_events_by_timesort" -> calendario(cuerpo);
            default -> "{}";
        };
    }
}
