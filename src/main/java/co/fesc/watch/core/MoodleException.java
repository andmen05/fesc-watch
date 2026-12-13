package co.fesc.watch.core;

/** Error devuelto por el Aula Virtual (credenciales, token, funcion no disponible...). */
public class MoodleException extends Exception {

    private final String code;

    public MoodleException(String message, String code) {
        super(message);
        this.code = code == null ? "" : code;
    }

    public String code() {
        return code;
    }

    public boolean isAuthError() {
        return code.equals("invalidlogin")
                || code.equals("invalidtoken")
                || code.equals("accessexception")
                || code.equals("nologin")
                || code.equals("sitepolicynotagreed");
    }

    public boolean isFunctionUnavailable() {
        return code.equals("accessexception")
                || code.equals("invalidfunction")
                || code.equals("webservicesnotenabled");
    }
}
