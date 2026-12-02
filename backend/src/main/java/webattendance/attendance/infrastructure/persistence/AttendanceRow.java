package webattendance.attendance.infrastructure.persistence;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import webattendance.attendance.domain.Attendance;
import webattendance.attendance.domain.AttendanceRecord;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.worker.domain.WorkerType;

@Entity
@Table(name = "attendance_records")
class AttendanceRow {

    @Id
    private UUID id;

    @Column(name = "worker_id", nullable = false)
    private UUID workerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "worker_type", nullable = false, length = 20)
    private WorkerType workerType;

    @Column(name = "schedule_id")
    private UUID scheduleId;

    @Column(name = "formal_start_time", nullable = false)
    private LocalTime formalStartTime;

    @Column(name = "formal_end_time", nullable = false)
    private LocalTime formalEndTime;

    @Column(name = "tolerance_minutes", nullable = false)
    private int toleranceMinutes;

    @Column(name = "entry_at", nullable = false)
    private LocalDateTime entryAt;

    @Column(name = "exit_at")
    private LocalDateTime exitAt;

    @Column(name = "lunch_deduction_seconds")
    private Long lunchDeductionSeconds;

    @Column(name = "early_departure_authorized", nullable = false)
    private boolean earlyDepartureAuthorized;

    @Column(name = "overtime_requested", nullable = false)
    private boolean overtimeRequested;

    protected AttendanceRow() {}

    AttendanceRow(Attendance attendance) {
        id = attendance.id();
        workerId = attendance.marks().workerId();
        workerType = attendance.workerType();
        scheduleId = attendance.scheduleId();
        formalStartTime = attendance.schedule().startTime();
        formalEndTime = attendance.schedule().endTime();
        toleranceMinutes = attendance.schedule().toleranceMinutes();
        entryAt = attendance.marks().entryAt();
        exitAt = attendance.marks().exitAt().orElse(null);
        lunchDeductionSeconds = attendance.lunchDeduction() == null ? null : attendance.lunchDeduction().getSeconds();
        earlyDepartureAuthorized = attendance.earlyDepartureAuthorized();
        overtimeRequested = attendance.overtimeRequested();
    }

    Attendance toDomain() {
        AttendanceRecord marks = new AttendanceRecord(workerId, entryAt);
        if (exitAt != null) {
            marks = marks.withExit(exitAt);
        }
        Duration deduction = lunchDeductionSeconds == null ? null : Duration.ofSeconds(lunchDeductionSeconds);
        return new Attendance(id, workerType, new WorkSchedule(formalStartTime, formalEndTime, toleranceMinutes),
                scheduleId, marks, deduction, earlyDepartureAuthorized, overtimeRequested);
    }
}
