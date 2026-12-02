package webattendance.user.application;

public final class UserConflictException extends RuntimeException {
    public UserConflictException(String message) {
        super(message);
    }
}
