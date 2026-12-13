package co.fesc.watch.core;

/** Sesion completa: credenciales + token emitido por el Aula Virtual. */
public record Account(
        String user,
        String pass,
        String token,
        long userId,
        String fullName
) {
    public Account withToken(String newToken, long newUserId, String newFullName) {
        return new Account(user, pass, newToken, newUserId, newFullName);
    }
}
