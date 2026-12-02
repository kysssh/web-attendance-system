package webattendance.user.application;

public final class UserNotFoundException extends RuntimeException {
    public UserNotFoundException() {
        super("Cuenta de acceso no encontrada.");
    }
}
