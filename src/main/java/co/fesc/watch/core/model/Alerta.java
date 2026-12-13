package co.fesc.watch.core.model;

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
