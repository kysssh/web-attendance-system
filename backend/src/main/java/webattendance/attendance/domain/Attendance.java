package webattendance.attendance.domain;

import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

import webattendance.schedule.domain.WorkSchedule;
import webattendance.worker.domain.WorkerType;

/** Marcaciones, decisiones de cierre y horario histórico con el que se abrió la asistencia. */
public record Attendance(UUID id, WorkerType workerType, WorkSchedule schedule, UUID scheduleId,
                         AttendanceRecord marks, Duration lunchDeduction, boolean earlyDepartureAuthorized,
                         boolean overtimeRequested) {

    public Attendance {
        Objects.requireNonNull(id);
        Objects.requireNonNull(workerType);
        Objects.requireNonNull(schedule);
        Objects.requireNonNull(marks);
        if (marks.isOpen()) {
            if (lunchDeduction != null || earlyDepartureAuthorized || overtimeRequested) {
                throw new IllegalArgumentException("Las decisiones de cierre requieren una asistencia cerrada.");
            }
        } else {
            var exit = marks.exitAt().orElseThrow();
            Duration presence = Duration.between(marks.entryAt(), exit);
            if (lunchDeduction == null || lunchDeduction.isNegative() || lunchDeduction.compareTo(presence) > 0) {
                throw new IllegalArgumentException("El refrigerio no puede superar el tiempo de permanencia.");
            }
            if (scheduleId != null && !exit.toLocalDate().equals(marks.entryAt().toLocalDate())) {
                throw new IllegalArgumentException("Las dos marcaciones deben pertenecer a la misma fecha.");
            }
        }
    }

    public Attendance withMarks(AttendanceRecord adjustedMarks, Duration adjustedLunch) {
        return new Attendance(id, workerType, schedule, scheduleId, adjustedMarks, adjustedLunch,
                earlyDepartureAuthorized, overtimeRequested);
    }
}
