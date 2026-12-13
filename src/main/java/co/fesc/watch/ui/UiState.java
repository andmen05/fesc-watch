package co.fesc.watch.ui;

/** Estado de la interfaz. Vive en MainWindow y sobrevive al cambio de tema. */
public final class UiState {

    /** Secciones del sidebar, en el orden de Ctrl+1…7. */
    public enum Vista {
        INICIO("Inicio", Icons.INICIO),
        TAREAS("Tareas", Icons.TAREAS),
        CURSOS("Mis Cursos", Icons.CURSOS),
        AGENDA("Agenda", Icons.AGENDA),
        MATERIAL("Material", Icons.MATERIAL),
        NOTAS("Notas", Icons.NOTAS),
        FECHAS("Fechas oficiales", Icons.CALENDARIO);

        public final String label;
        public final char icono;

        Vista(String label, char icono) {
            this.label = label;
            this.icono = icono;
        }
    }

    /** Filtro de la lista de tareas (Inicio y Tareas). */
    public enum Filtro {
        PENDIENTES("Pendientes"),
        SEMANA("Esta semana"),
        ATRASADAS("Atrasadas"),
        ENTREGADAS("Entregadas"),
        TODAS("Todo");

        public final String label;

        Filtro(String label) {
            this.label = label;
        }
    }

    public Vista vista = Vista.INICIO;
    /** -1 = todos los cursos. */
    public long cursoSeleccionado = -1;
    public Filtro filtro = Filtro.PENDIENTES;
    public String busqueda = "";
    public boolean verAnio;
    public boolean mostrarAtrasadas;
    /** Día elegido en el mini calendario; null = sin filtro de día. */
    public java.time.LocalDate dia;
}
