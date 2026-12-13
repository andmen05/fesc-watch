package co.fesc.watch.core.model;

/** Un curso del aula virtual. */
public record Course(long id, String fullName, String shortName, long startDate) {

    public Course(long id, String fullName, String shortName) {
        this(id, fullName, shortName, 0);
    }

    /** Curso virtual "Todos" para la barra lateral. */
    public static Course all() {
        return new Course(-1, "Todos los cursos", "Todos", 0);
    }

    public boolean isAll() {
        return id == -1;
    }
}
