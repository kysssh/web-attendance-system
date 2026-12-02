package webattendance.attendance.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import webattendance.schedule.domain.WorkScheduleVersion;

public interface AttendanceRoster {
    record Assignment(UUID workerId, LocalDate date, WorkScheduleVersion schedule) {}

    /** Consulta en bloque la actividad y el horario aplicable por fecha. */
    List<Assignment> list(LocalDate from, LocalDate to, UUID workerId);
}
