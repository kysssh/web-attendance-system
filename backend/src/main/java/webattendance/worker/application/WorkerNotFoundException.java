package webattendance.worker.application;

public class WorkerNotFoundException extends RuntimeException {
    public WorkerNotFoundException() {
        super("Trabajador no encontrado.");
    }
}
