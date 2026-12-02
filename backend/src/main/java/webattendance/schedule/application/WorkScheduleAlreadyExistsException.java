package webattendance.schedule.application;

/** Indica que la creación chocó con un horario formal ya vigente. */
public final class WorkScheduleAlreadyExistsException extends IllegalStateException {

    public WorkScheduleAlreadyExistsException() {
        super("Ya existe un horario formal vigente.");
    }
}
