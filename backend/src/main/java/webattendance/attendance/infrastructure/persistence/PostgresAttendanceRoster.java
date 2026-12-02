package webattendance.attendance.infrastructure.persistence;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import webattendance.attendance.application.AttendanceRoster;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.schedule.domain.WorkScheduleVersion;

@Repository
class PostgresAttendanceRoster implements AttendanceRoster {
    private final JdbcClient jdbc;

    PostgresAttendanceRoster(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Assignment> list(LocalDate from, LocalDate to, UUID workerId) {
        var query = jdbc.sql("""
                select w.id worker_id, d.day::date as day, s.id schedule_id, s.start_time, s.end_time,
                       s.tolerance_minutes, s.effective_from
                from workers w
                cross join generate_series(cast(:from as timestamp), cast(:to as timestamp), interval '1 day') d(day)
                join lateral (
                    select a.active from worker_activity a
                    where a.worker_id = w.id and a.effective_from <= d.day::date
                    order by a.effective_from desc limit 1
                ) activity on activity.active
                left join lateral (
                    select s.* from work_schedules s
                    where s.worker_id = w.id and s.effective_from <= d.day::date and not s.superseded
                    order by s.effective_from desc limit 1
                ) s on true
                """ + (workerId == null ? "" : "where w.id = :workerId"))
                .param("from", from).param("to", to);
        if (workerId != null) {
            query.param("workerId", workerId);
        }
        return query.query((rs, n) -> {
            UUID worker = rs.getObject("worker_id", UUID.class);
            UUID schedule = rs.getObject("schedule_id", UUID.class);
            return new Assignment(worker, rs.getObject("day", LocalDate.class), schedule == null ? null :
                    new WorkScheduleVersion(schedule, worker, new WorkSchedule(rs.getObject("start_time", LocalTime.class),
                            rs.getObject("end_time", LocalTime.class), rs.getInt("tolerance_minutes")),
                            rs.getObject("effective_from", LocalDate.class), false));
        }).list();
    }
}
