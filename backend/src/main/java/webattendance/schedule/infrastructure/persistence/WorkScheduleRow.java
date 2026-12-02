package webattendance.schedule.infrastructure.persistence;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.schedule.domain.WorkScheduleVersion;

@Entity
@Table(name = "work_schedules")
class WorkScheduleRow {

    @Id
    private UUID id;

    @Column(name = "worker_id", nullable = false)
    private UUID workerId;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "tolerance_minutes", nullable = false)
    private int toleranceMinutes;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(nullable = false)
    private boolean superseded;

    protected WorkScheduleRow() {}

    WorkScheduleRow(WorkScheduleVersion version) {
        id = version.id();
        workerId = version.workerId();
        startTime = version.schedule().startTime();
        endTime = version.schedule().endTime();
        toleranceMinutes = version.schedule().toleranceMinutes();
        effectiveFrom = version.effectiveFrom();
        superseded = version.superseded();
    }

    WorkScheduleVersion toDomain() {
        return new WorkScheduleVersion(id, workerId, new WorkSchedule(startTime, endTime, toleranceMinutes),
                effectiveFrom, superseded);
    }

    void supersede() {
        superseded = true;
    }
}
