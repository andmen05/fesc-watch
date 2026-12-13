package co.fesc.watch.ui;

import co.fesc.watch.core.model.Course;
import co.fesc.watch.core.model.Item;

import java.time.Instant;
import java.util.List;

/** Datos de ejemplo para revisar el diseno sin conectarse al aula. */
public final class Demo {

    private Demo() {
    }

    public static List<Course> cursos() {
        return List.of(
                new Course(11, "Calculo Multivariado - Software", "Calculo Multivariado"),
                new Course(12, "Codificacion y Pruebas del Software - Software", "Codificacion y Pruebas"),
                new Course(13, "Contabilidad y Costos - Software G1", "Contabilidad y Costos"),
                new Course(14, "Desarrollo Avanzado de Aplicaciones en Red - Software", "Desarrollo Avanzado"),
                new Course(15, "Electiva II - Tendencia en Innovacion Tecnologica - Software", "Electiva II"),
                new Course(16, "Estadistica y Probabilidad - Software Noct", "Estadistica"),
                new Course(17, "Modulo de Apoyo para Estudiantes - FESC", "Modulo de Apoyo"),
                new Course(18, "Practica Empresarial Grupo Intensivo", "Practica Empresarial"),
                // Curso viejo: todo lo suyo debe quedar fuera de la vista
                new Course(9, "Programacion I - Software 2024", "Programacion I (2024)", 1_706_745_600L)
        );
    }

    public static List<Item> items() {
        long ahora = Instant.now().getEpochSecond();
        long h = 3_600L;
        long d = 86_400L;

        return List.of(
                new Item(Item.Kind.TAREA, 14, "Desarrollo Avanzado", "Unidad 3",
                        4501, 9001, "Taller 3 - Consumo de API REST con Java",
                        "https://www.virtual.fesc.edu.co/moodle/mod/assign/view.php?id=4501",
                        ahora + 5 * h, ahora + 2 * d, ahora - 6 * d, 0,
                        Boolean.FALSE, null, null, 0),

                new Item(Item.Kind.EXAMEN, 16, "Estadistica", "Unidad 4",
                        4502, 9002, "Quiz Unidad 4 - Distribuciones de probabilidad",
                        "https://www.virtual.fesc.edu.co/moodle/mod/quiz/view.php?id=4502",
                        ahora + 2 * d + 3 * h, ahora + 2 * d + 3 * h, ahora, ahora - d,
                        Boolean.FALSE, null, null, 0),

                new Item(Item.Kind.TAREA, 11, "Calculo Multivariado", "Semana 5",
                        4503, 9003, "Ejercicios de integrales dobles",
                        "https://www.virtual.fesc.edu.co/moodle/mod/assign/view.php?id=4503",
                        ahora - 8 * h, ahora + d, ahora - 8 * d, 0,
                        Boolean.FALSE, null, null, 0),

                new Item(Item.Kind.TAREA, 12, "Codificacion y Pruebas", "Unidad 2",
                        4504, 9004, "Informe de pruebas unitarias",
                        "https://www.virtual.fesc.edu.co/moodle/mod/assign/view.php?id=4504",
                        ahora + 6 * d, ahora + 9 * d, ahora - 2 * d, 0,
                        Boolean.TRUE, "4.2", null, 0),

                new Item(Item.Kind.TAREA, 13, "Contabilidad y Costos", "Semana 4",
                        4505, 9005, "Estado de resultados - Empresa modelo",
                        "https://www.virtual.fesc.edu.co/moodle/mod/assign/view.php?id=4505",
                        ahora + 3 * h, ahora + 4 * d, ahora - 5 * d, 0,
                        Boolean.TRUE, null, null, 0),

                new Item(Item.Kind.MATERIAL, 14, "Desarrollo Avanzado", "Unidad 4",
                        4506, 9006, "Guia de despliegue con Docker",
                        "https://www.virtual.fesc.edu.co/moodle/mod/resource/view.php?id=4506",
                        0, 0, 0, ahora - 2 * h,
                        null, null, "Guia-Docker.pdf", 1_840_000),

                new Item(Item.Kind.MATERIAL, 11, "Calculo Multivariado", "Semana 6",
                        4507, 9007, "Video clase - Cambio de coordenadas",
                        "https://www.virtual.fesc.edu.co/moodle/mod/url/view.php?id=4507",
                        0, 0, 0, ahora - 5 * h,
                        null, null, null, 0),

                new Item(Item.Kind.FORO, 15, "Electiva II", "General",
                        4508, 9008, "Foro de discusion - Tendencias 2027",
                        "https://www.virtual.fesc.edu.co/moodle/mod/forum/view.php?id=4508",
                        0, 0, 0, ahora - d,
                        null, null, null, 0),

                new Item(Item.Kind.EVENTO, 18, "Practica Empresarial", null,
                        0, 9009, "Sustentacion de practica empresarial",
                        "https://www.virtual.fesc.edu.co/moodle/calendar/view.php",
                        ahora + 9 * d, ahora + 9 * d + 2 * h, 0, 0,
                        null, null, null, 0),

                // Basura de periodos viejos: no debe aparecer en ninguna vista
                new Item(Item.Kind.TAREA, 9, "Programacion I (2024)", "Unidad 1",
                        9001, 19001, "Taller 1 - Estructuras de control",
                        "https://www.virtual.fesc.edu.co/moodle/mod/assign/view.php?id=9001",
                        1_704_067_200L, 1_704_067_200L, 1_704_067_200L, 0,
                        Boolean.FALSE, null, null, 0),
                new Item(Item.Kind.MATERIAL, 9, "Programacion I (2024)", "Unidad 1",
                        9002, 19002, "Guia de instalacion de JDK",
                        "https://www.virtual.fesc.edu.co/moodle/mod/url/view.php?id=9002",
                        0, 0, 0, 0,
                        null, null, null, 0)
        );
    }
}
