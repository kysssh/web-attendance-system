package webattendance.worker.application;

public final class WorkerNotFoundException extends RuntimeException {
    public WorkerNotFoundException() {
        super("Laborador no encontrado.");
    }
}
