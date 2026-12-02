package webattendance.attendance.domain;

import java.time.Duration;
import java.util.Objects;
import java.util.UUID;

import webattendance.schedule.domain.WorkSchedule;
import webattendance.worker.domain.WorkerType;

/** Marcaciones y contexto histórico fijado al registrar la entrada. */
public record Attendance(UUID id, WorkerType workerType, WorkSchedule schedule,
                         AttendanceRecord marks, Duration lunchDeduction) {

    public Attendance {
        Objects.requireNonNull(id);
        Objects.requireNonNull(workerType);
        Objects.requireNonNull(schedule);
        Objects.requireNonNull(marks);
        if (marks.isOpen() != (lunchDeduction == null)) {
            throw new IllegalArgumentException("El refrigerio solo se registra al cerrar una asistencia.");
        }
        if (!marks.isOpen()) {
            Duration presence = Duration.between(marks.entryAt(), marks.exitAt().orElseThrow());
            if (lunchDeduction.isNegative() || lunchDeduction.compareTo(presence) > 0) {
                throw new IllegalArgumentException("El refrigerio no puede superar el tiempo de permanencia.");
            }
        }
    }
}
