package webattendance.schedule.application;

/** Indica que se intentó actualizar el horario antes de configurarlo. */
public final class WorkScheduleNotFoundException extends IllegalStateException {

    public WorkScheduleNotFoundException() {
        super("Aún no se ha configurado el horario formal.");
    }
}
