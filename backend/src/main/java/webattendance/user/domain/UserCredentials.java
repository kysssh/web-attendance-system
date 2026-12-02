package webattendance.user.domain;

/** Datos internos para el proveedor de autenticación. */
public record UserCredentials(UserAccount account, String passwordHash) {

    @Override
    public String toString() {
        return "UserCredentials[account=" + account + "]";
    }
}
