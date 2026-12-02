package webattendance.schedule.infrastructure.persistence;

import java.time.LocalTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import webattendance.schedule.application.WorkScheduleAlreadyExistsException;
import webattendance.schedule.application.WorkScheduleNotFoundException;
import webattendance.schedule.application.WorkScheduleService;
import webattendance.schedule.domain.WorkSchedule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Verificación optativa de Flyway, JPA y las restricciones sobre una base de pruebas PostgreSQL. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
class WorkSchedulePersistenceIT {

    private final WorkScheduleService schedules;
    private final JdbcTemplate jdbc;

    @Autowired
    WorkSchedulePersistenceIT(WorkScheduleService schedules, JdbcTemplate jdbc) {
        this.schedules = schedules;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void startsWithoutBusinessData() {
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM work_schedule", Long.class),
                "Usa una base de pruebas sin horarios configurados.");
    }

    @Test
    void loadsTheMigrationAndPersistsTheOnlyCurrentSchedule() {
        WorkSchedule original = new WorkSchedule(LocalTime.of(8, 0), LocalTime.of(17, 0));
        WorkSchedule replacement = new WorkSchedule(LocalTime.of(9, 0), LocalTime.of(18, 0));

        assertEquals(1L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1' AND success", Long.class));
        assertEquals(Optional.empty(), schedules.findCurrent());
        assertThrows(WorkScheduleNotFoundException.class, () -> schedules.update(replacement));
        assertEquals(original, schedules.create(original));
        assertEquals(Optional.of(original), schedules.findCurrent());
        assertThrows(WorkScheduleAlreadyExistsException.class, () -> schedules.create(replacement));
        assertEquals(Optional.of(original), schedules.findCurrent());
        assertEquals(replacement, schedules.update(replacement));
        assertEquals(Optional.of(replacement), schedules.findCurrent());
        assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM work_schedule", Long.class));
    }

    @ParameterizedTest
    @CsvSource({"2,08:00,17:00", "1,17:00,08:00", "1,08:00:01,17:00", "1,08:00,24:00:00"})
    void rejectsRowsOutsideTheSchemaInvariants(short id, String start, String end) {
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("""
                INSERT INTO work_schedule (id, start_time, end_time)
                VALUES (?, CAST(? AS time), CAST(? AS time))
                """, id, start, end));
    }
}
