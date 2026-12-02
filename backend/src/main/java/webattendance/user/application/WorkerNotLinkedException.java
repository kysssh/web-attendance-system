package webattendance.user.application;

public final class WorkerNotLinkedException extends RuntimeException {
    public WorkerNotLinkedException() {
        super("La cuenta no tiene una ficha vinculada");
    }
}
