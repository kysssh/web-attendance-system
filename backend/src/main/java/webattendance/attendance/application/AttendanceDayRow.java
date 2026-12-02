package webattendance.attendance.application;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import webattendance.calculation.domain.AttendanceCalculator;
import webattendance.policy.domain.LaborPolicies;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.schedule.domain.WorkScheduleVersion;
import webattendance.worker.domain.Worker;
import webattendance.worker.domain.WorkerType;

/** Vista de una fecha por laborador. Las jornadas heredadas con varios intervalos quedan para revisión. */
public record AttendanceDayRow(Worker worker, WorkScheduleVersion assignedSchedule,
                               List<AttendanceQueryService.View> intervals, boolean absent, boolean justified) {

    public UUID attendanceId() {
        return intervals.isEmpty() ? null : primary().attendance().id();
    }

    public List<UUID> attendanceIds() {
        return intervals.stream().map(view -> view.attendance().id()).toList();
    }

    public WorkerType workerType() {
        return intervals.isEmpty() ? worker.type() : primary().attendance().workerType();
    }

    public UUID scheduleId() {
        if (!intervals.isEmpty()) {
            return primary().attendance().scheduleId();
        }
        return assignedSchedule == null ? null : assignedSchedule.id();
    }

    public WorkSchedule schedule() {
        if (!intervals.isEmpty()) {
            return primary().attendance().schedule();
        }
        return assignedSchedule == null ? null : assignedSchedule.schedule();
    }

    public LocalDateTime entryAt() {
        return intervals.isEmpty() ? null : intervals.getFirst().attendance().marks().entryAt();
    }

    public LocalDateTime exitAt() {
        return status() == AttendanceStatus.CLOSED
                ? intervals.getLast().attendance().marks().exitAt().orElseThrow() : null;
    }

    public AttendanceStatus status() {
        if (intervals.isEmpty()) {
            return AttendanceStatus.NO_ENTRY;
        }
        return primary().attendance().marks().isOpen() ? AttendanceStatus.OPEN : AttendanceStatus.CLOSED;
    }

    public boolean late() {
        return !intervals.isEmpty() && intervals.getFirst().late();
    }

    public boolean corrected() {
        return intervals.stream().anyMatch(view -> !view.corrections().isEmpty());
    }

    public boolean earlyDepartureAuthorized() {
        return !intervals.isEmpty() && primary().attendance().earlyDepartureAuthorized();
    }

    public boolean overtimeRequested() {
        return !intervals.isEmpty() && primary().attendance().overtimeRequested();
    }

    public boolean requiresReview() {
        return intervals.size() > 1;
    }

    public AttendanceCalculator.Totals calculations() {
        if (absent) {
            var length = Duration.between(schedule().startTime(), schedule().endTime());
            var lost = length.minusMinutes(LaborPolicies.LUNCH_MINUTES);
            var zero = Duration.ZERO;
            return new AttendanceCalculator.Totals(zero, zero, zero, zero, zero,
                    lost.isNegative() ? zero : lost, zero, zero, zero);
        }
        return intervals.size() == 1 ? intervals.getFirst().calculations() : null;
    }

    private AttendanceQueryService.View primary() {
        return intervals.stream().filter(view -> view.attendance().marks().isOpen())
                .findFirst().orElseGet(intervals::getLast);
    }
}
