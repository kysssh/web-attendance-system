package webattendance.schedule.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import webattendance.schedule.application.WorkScheduleService;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.worker.application.WorkerService;
import webattendance.worker.domain.WorkerType;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
class WorkSchedulePersistenceIT {
    @Autowired
    private WorkScheduleService schedules;

    @Autowired
    private WorkerService workers;

    @Autowired
    private Clock clock;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void preservesVersionsAndSelectsOnlyTheLatestApplicableAssignment() {
        var worker = workers.register("Ana", "Ejemplo", WorkerType.ADMINISTRATIVE, null, true);
        var other = workers.register("Juan", "Ejemplo", WorkerType.ADMINISTRATIVE, null, true);
        var today = LocalDate.now(clock);
        var first = new WorkSchedule(LocalTime.of(8, 0), LocalTime.of(17, 0), 5);
        var second = new WorkSchedule(LocalTime.of(9, 0), LocalTime.of(18, 0), 10);
        var original = schedules.assign(worker.id(), first, today);
        var future = schedules.assign(worker.id(), second, today.plusDays(1));
        schedules.assign(other.id(), first, today);
        var replacement = schedules.assign(worker.id(), second, today);
        var history = schedules.history(worker.id());

        assertEquals(replacement, schedules.current(worker.id()));
        assertEquals(future, schedules.applicable(worker.id(), today.plusDays(1)).orElseThrow());
        assertEquals(first, schedules.current(other.id()).schedule());
        assertEquals(3, history.size());
        assertEquals(original.id(), history.getLast().id());
        assertEquals(true, history.getLast().superseded());
        assertEquals(4L, jdbc.queryForObject("select count(*) from flyway_schema_history where version in ('4','5','6','7')", Long.class));
    }

    @ParameterizedTest
    @CsvSource({"17:00,08:00,5", "08:00:01,17:00,5", "08:00,24:00,5", "08:00,17:00,-1", "08:00,17:00,1440"})
    void rejectsInvalidSchedulesInPostgreSql(String start, String end, int tolerance) {
        var worker = workers.register("Ana", "Ejemplo", WorkerType.ADMINISTRATIVE, null, true);
        assertThrows(DataIntegrityViolationException.class, () -> insert(worker.id(), start, end, tolerance));
    }

    @Test
    void rejectsTwoUsableVersionsForTheSameLaborerAndEffectiveDate() {
        var worker = workers.register("Ana", "Ejemplo", WorkerType.ADMINISTRATIVE, null, true);
        insert(worker.id(), "08:00", "17:00", 5);
        assertThrows(DataIntegrityViolationException.class, () -> insert(worker.id(), "09:00", "18:00", 10));
    }

    private void insert(Object workerId, String start, String end, int tolerance) {
        jdbc.update("""
                insert into work_schedules (id, worker_id, start_time, end_time, tolerance_minutes, effective_from)
                values (gen_random_uuid(), ?, cast(? as time), cast(? as time), ?, ?)
                """, workerId, start, end, tolerance, LocalDate.now(clock));
    }
}
