package webattendance.attendance.application;

public final class AttendanceConflictException extends RuntimeException {

    public AttendanceConflictException(String message) {
        super(message);
    }
}
