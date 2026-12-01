package webattendance.schedule.infrastructure.persistence;

import java.time.LocalTime;

import webattendance.schedule.domain.WorkSchedule;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Representación JPA de la fila de configuración del horario formal. */
@Entity
@Table(name = "work_schedule")
class WorkScheduleRow {

    @Id
    private Short id;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    protected WorkScheduleRow() {
    }

    WorkSchedule toDomain() {
        return new WorkSchedule(startTime, endTime);
    }
}
