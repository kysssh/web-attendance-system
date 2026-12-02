package webattendance.attendance.application;

public final class AttendanceNotFoundException extends RuntimeException {

    public AttendanceNotFoundException() {
        super("La asistencia no existe.");
    }
}
