package co.fesc.watch.core.model;

/**
 * Un elemento del aula: tarea, cuestionario, material, foro o evento de calendario.
 *
 * @param due      epoch en segundos de la fecha de entrega (0 = sin fecha)
 * @param cutoff   epoch en segundos del cierre definitivo (0 = sin cierre)
 * @param open     epoch en segundos de apertura (0 = desconocido)
 * @param modified epoch en segundos de la ultima modificacion (0 = desconocido)
 * @param submitted null = no aplica, true/false = estado de entrega
 */
public record Item(
        Kind kind,
        long courseId,
        String courseName,
        String section,
        long cmid,
        long instanceId,
        String title,
        String url,
        long due,
        long cutoff,
        long open,
        long modified,
        Boolean submitted,
        String grade,
        String detail,
        long sizeBytes
) {

    public enum Kind {
        TAREA("Tarea"),
        EXAMEN("Cuestionario"),
        MATERIAL("Material"),
        FORO("Foro"),
        EVENTO("Evento");

        private final String label;

        Kind(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** Identificador estable entre ejecuciones. */
    public String uid() {
        long key = cmid > 0 ? cmid : instanceId;
        return kind.name() + ":" + key;
    }

    public boolean hasDue() {
        return due > 0;
    }

    public boolean isDone() {
        return Boolean.TRUE.equals(submitted);
    }

    public boolean isGraded() {
        return grade != null && !grade.isBlank();
    }

    public boolean isPending() {
        return (kind == Kind.TAREA || kind == Kind.EXAMEN) && !isDone();
    }

    public Item withSubmission(Boolean newSubmitted, String newGrade) {
        return new Item(kind, courseId, courseName, section, cmid, instanceId, title, url,
                due, cutoff, open, modified, newSubmitted, newGrade, detail, sizeBytes);
    }
}
