package webattendance.attendance.application;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class AbsenceTest {
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);
    private static final LocalDate TUESDAY = MONDAY.plusDays(1);

    @Test
    void requiresAFinishedWorkdayWithScheduleAndNoMarks() {
        assertTrue(AttendanceQueryService.isAbsence(MONDAY, TUESDAY, true, true));
        assertFalse(AttendanceQueryService.isAbsence(MONDAY, MONDAY, true, true));
        assertFalse(AttendanceQueryService.isAbsence(TUESDAY, MONDAY, true, true));
        assertFalse(AttendanceQueryService.isAbsence(MONDAY.minusDays(2), TUESDAY, true, true));
        assertFalse(AttendanceQueryService.isAbsence(MONDAY, TUESDAY, false, true));
        assertFalse(AttendanceQueryService.isAbsence(MONDAY, TUESDAY, true, false));
    }
}
