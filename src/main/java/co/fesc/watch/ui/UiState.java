package co.fesc.watch.ui;

/** Estado de la interfaz. Vive en MainWindow y sobrevive al cambio de tema. */
public final class UiState {

    /** Secciones del sidebar, en el orden de Ctrl+1…5. Cada una responde una sola pregunta. */
    public enum Vista {
        INICIO("Inicio", "Lo que viene en los próximos 7 días", Icons.INICIO),
        TAREAS("Tareas", "Todo lo que hay que entregar, de lo más urgente a lo menos", Icons.TAREAS),
        CALENDARIO("Calendario", "Tus entregas y las fechas oficiales de la FESC", Icons.AGENDA),
        MATERIAL("Material", "Archivos, enlaces y foros, lo más reciente primero", Icons.MATERIAL),
        NOTAS("Notas", "Lo que ya te calificaron, por curso", Icons.NOTAS);

        public final String label;
        public final String pista;
        public final char icono;

        Vista(String label, String pista, char icono) {
            this.label = label;
            this.pista = pista;
            this.icono = icono;
        }
    }

    /** Pestañas de Tareas. */
    public enum Filtro {
        PENDIENTES("Por entregar"),
        ATRASADAS("Atrasadas"),
        ENTREGADAS("Entregadas"),
        TODAS("Todas");

        public final String label;

        Filtro(String label) {
            this.label = label;
        }
    }

    /** Pestañas de Calendario. */
    public enum Calendario {
        SEMANA("Próximos 7 días"),
        MES("Próximos 30 días"),
        OFICIALES("Fechas oficiales FESC");

        public final String label;

        Calendario(String label) {
            this.label = label;
        }
    }

    public Vista vista = Vista.INICIO;
    /** -1 = todos los cursos. */
    public long cursoSeleccionado = -1;
    public Filtro filtro = Filtro.PENDIENTES;
    public Calendario calendario = Calendario.SEMANA;
    public String busqueda = "";
    public boolean verAnio;
    /** Día elegido en el mini calendario; null = sin filtro de día. */
    public java.time.LocalDate dia;

    public boolean buscando() {
        return busqueda != null && !busqueda.isBlank();
    }
}
