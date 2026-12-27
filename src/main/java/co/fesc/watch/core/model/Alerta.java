package co.fesc.watch.core.model;

import java.util.Comparator;

/** Una alerta generada al comparar la ultima foto del aula con la anterior. */
public record Alerta(
        Kind kind,
        Item item,
        String title,
        String body,
        long createdAt
) {

    public enum Kind {
        NUEVO,
        ACTUALIZADO,
        FECHA_CAMBIADA,
        POR_VENCER,
        PERDIDA,
        NOTA,
        ACADEMICO,
        INFO
    }

    /** Lo que se puede perder va primero; el material y los foros, al final. */
    public static final Comparator<Alerta> POR_URGENCIA = Comparator
            .comparingInt((Alerta a) -> a.esUrgente() ? 0 : a.prioridad())
            .thenComparingLong(a -> a.item() != null && a.item().hasDue() ? a.item().due() : Long.MAX_VALUE);

    private int prioridad() {
        return switch (kind) {
            case POR_VENCER -> 1;
            case PERDIDA -> 2;
            case FECHA_CAMBIADA -> 3;
            case ACADEMICO -> 4;
            case NUEVO -> 5;
            case NOTA -> 6;
            case ACTUALIZADO -> 7;
            case INFO -> 8;
        };
    }

    /** Vence en 24 h o menos, o es una fecha oficial de hoy o que cierra ya: suena y nunca se agrupa. */
    public boolean esUrgente() {
        if (kind == Kind.POR_VENCER) {
            return item.due() - createdAt <= 86_400L;
        }
        return kind == Kind.ACADEMICO && title != null && (title.startsWith("Hoy")
                || title.startsWith("Cierra mañana") || title.startsWith("Último día"));
    }

    public static Alerta info(String title, String body) {
        return new Alerta(Kind.INFO, null, title, body, System.currentTimeMillis() / 1000);
    }

    public static Alerta academico(String title, String body, long now) {
        return new Alerta(Kind.ACADEMICO, null, title, body, now);
    }

    public String emoji() {
        return switch (kind) {
            case NUEVO -> "\uD83C\uDD95";
            case ACTUALIZADO -> "\uD83D\uDCDA";
            case FECHA_CAMBIADA -> "\uD83D\uDCDD";
            case POR_VENCER -> "\u23F0";
            case PERDIDA -> "\u274C";
            case NOTA -> "\u2705";
            case ACADEMICO -> "\uD83D\uDCC5";
            case INFO -> "\u2139";
        };
    }
}
