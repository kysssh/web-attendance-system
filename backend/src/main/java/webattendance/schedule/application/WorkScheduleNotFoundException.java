package webattendance.schedule.application;

public final class WorkScheduleNotFoundException extends RuntimeException {
    public WorkScheduleNotFoundException() {
        super("El laborador no tiene un horario formal vigente.");
    }
}
