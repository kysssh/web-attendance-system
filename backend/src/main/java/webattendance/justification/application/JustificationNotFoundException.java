package webattendance.justification.application;

public final class JustificationNotFoundException extends RuntimeException {
    public JustificationNotFoundException() {
        super("La justificación solicitada no existe.");
    }
}
