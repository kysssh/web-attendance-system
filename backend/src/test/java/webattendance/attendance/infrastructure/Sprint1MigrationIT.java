package webattendance.attendance.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Verifica V3, V6 y la actualización de datos heredados a V7 en una base separada y vacía. */
class Sprint1MigrationIT {
    @Test
    void migratesWithoutInventingNamesDatesOrAuthorizationForHistoricalAttendance() {
        String url = System.getenv("SPRING_DATASOURCE_URL");
        String user = System.getenv("SPRING_DATASOURCE_USERNAME");
        String password = System.getenv("SPRING_DATASOURCE_PASSWORD");
        var jdbc = new JdbcTemplate(new DriverManagerDataSource(url, user, password));

        assertNull(jdbc.queryForObject("select to_regclass('workers')::text", String.class),
                "Usa una base descartable y vacía para Sprint1MigrationIT.");
        Flyway.configure().dataSource(url, user, password).target(MigrationVersion.fromVersion("3")).load().migrate();
        var worker = UUID.randomUUID();
        var second = UUID.randomUUID();
        var day = LocalDate.of(2025, 4, 15);
        var firstMark = UUID.randomUUID();

        jdbc.update("insert into work_schedule values (1, time '08:00', time '17:00')");
        for (UUID id : new UUID[] { worker, second }) {
            jdbc.update("insert into workers values (?, ?, 'TEACHER', repeat('x',60))", id, "Ana María de la Rosa");
        }
        jdbc.update("""
                insert into attendance_records values (?, ?, 'TEACHER', time '07:00', time '15:00', ?, ?, 2700)
                """, firstMark, worker, day.atTime(7, 31, 12), day.atTime(12, 30));
        jdbc.update("""
                insert into attendance_records values (?, ?, 'TEACHER', time '07:00', time '15:00', ?, ?, 0)
                """, UUID.randomUUID(), worker, day.atTime(13, 0), day.atTime(15, 11));

        Flyway.configure().dataSource(url, user, password).target(MigrationVersion.fromVersion("6")).load().migrate();
        var correctionId = UUID.randomUUID();
        jdbc.update("""
                insert into attendance_corrections (id, attendance_id, field, previous_at, new_at, reason,
                    corrected_at, corrected_by) values (?, ?, 'ENTRY', ?, ?, 'Motivo registrado en V6', now(), 'admin')
                """, correctionId, firstMark, day.atTime(7, 35), day.atTime(7, 31, 12));
        Flyway.configure().dataSource(url, user, password).target(MigrationVersion.fromVersion("7")).load().migrate();
        assertEquals(0L, jdbc.queryForObject("select count(*) from users", Long.class));
        var accountId = UUID.randomUUID();
        jdbc.update("""
                insert into users (id, username, password_hash, role, active, worker_id, created_at)
                values (?, 'cuenta-v7', '$2a$10$' || repeat('x', 53), 'WORKER', true, ?, now())
                """, accountId, worker);
        Flyway.configure().dataSource(url, user, password).load().migrate();
        assertEquals(accountId, jdbc.queryForObject("select id from users where worker_id = ?", UUID.class, worker));
        assertEquals(0L, jdbc.queryForObject("select count(*) from attendance_justifications", Long.class));
        assertEquals(0L, jdbc.queryForObject("select count(*) from justification_documents", Long.class));

        assertEquals(2L, jdbc.queryForObject("select count(*) from workers", Long.class));
        assertEquals("Ana María de la Rosa", jdbc.queryForObject("select legacy_name from workers where id = ?",
                String.class, worker));
        assertNull(jdbc.queryForObject("select first_names from workers where id = ?", String.class, worker));
        assertNull(jdbc.queryForObject("select last_names from workers where id = ?", String.class, worker));
        assertEquals(0L, jdbc.queryForObject("""
                select count(*) from information_schema.columns
                where table_schema = current_schema() and table_name = 'workers' and column_name = 'password_hash'
                """, Long.class));
        assertEquals(1L, jdbc.queryForObject("select count(*) from legacy_work_schedule", Long.class));
        assertEquals(2L, jdbc.queryForObject("select count(*) from work_schedules", Long.class));
        assertEquals("08:00:00", jdbc.queryForObject("select start_time::text from work_schedules where worker_id = ?",
                String.class, worker));
        assertNotEquals(day, jdbc.queryForObject("select effective_from from work_schedules where worker_id = ?",
                LocalDate.class, worker));
        assertEquals(day, jdbc.queryForObject("select effective_from from worker_activity where worker_id = ?",
                LocalDate.class, worker));

        assertEquals(2L, jdbc.queryForObject("select count(*) from attendance_records", Long.class));
        assertEquals("07:00:00", jdbc.queryForObject(
                "select formal_start_time::text from attendance_records where id = ?", String.class, firstMark));
        assertEquals("07:31:12", jdbc.queryForObject(
                "select entry_at::time::text from attendance_records where id = ?", String.class, firstMark));
        assertEquals(2700L, jdbc.queryForObject(
                "select lunch_deduction_seconds from attendance_records where id = ?", Long.class, firstMark));
        assertNull(jdbc.queryForObject("select schedule_id from attendance_records where id = ?", UUID.class, firstMark));
        assertFalse(jdbc.queryForObject("select overtime_requested from attendance_records where id = ?", Boolean.class, firstMark));
        assertFalse(jdbc.queryForObject(
                "select early_departure_authorized from attendance_records where id = ?", Boolean.class, firstMark));
        assertEquals("admin", jdbc.queryForObject(
                "select corrected_by from attendance_corrections where id = ?", String.class, correctionId));
        assertNull(jdbc.queryForObject("select corrected_by_user_id from attendance_corrections where id = ?",
                UUID.class, correctionId));
        assertEquals(1L, jdbc.queryForObject("select count(*) from users", Long.class));
    }
}
