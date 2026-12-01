package webattendance.attendance.domain;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AttendanceRecordTest {

    private static final UUID WORKER_ID = new UUID(0L, 1L);
    private static final LocalDateTime ENTRY = LocalDateTime.of(2026, 4, 15, 8, 0);

    @Test
    void opensWithAnEntryAndNoExit() {
        AttendanceRecord attendance = new AttendanceRecord(WORKER_ID, ENTRY);

        assertEquals(WORKER_ID, attendance.workerId());
        assertEquals(ENTRY, attendance.entryAt());
        assertTrue(attendance.isOpen());
        assertEquals(Optional.empty(), attendance.exitAt());
    }

    @Test
    void addsAnExitWithoutMutatingTheOpenRecord() {
        AttendanceRecord open = new AttendanceRecord(WORKER_ID, ENTRY);
        LocalDateTime exit = ENTRY.plusHours(8);

        AttendanceRecord closed = open.withExit(exit);

        assertEquals(WORKER_ID, closed.workerId());
        assertEquals(ENTRY, closed.entryAt());
        assertEquals(Optional.of(exit), closed.exitAt());
        assertFalse(closed.isOpen());
        assertTrue(open.isOpen());
    }

    @Test
    void rejectsAnExitBeforeTheEntry() {
        AttendanceRecord attendance = new AttendanceRecord(WORKER_ID, ENTRY);

        assertThrows(IllegalArgumentException.class, () -> attendance.withExit(ENTRY.minusNanos(1)));
    }

    @Test
    void acceptsAnExitAtTheSameTimestampWithoutAssumingAMinimum() {
        AttendanceRecord attendance = new AttendanceRecord(WORKER_ID, ENTRY);

        assertEquals(Optional.of(ENTRY), attendance.withExit(ENTRY).exitAt());
    }

    @Test
    void comparesFullTimestampsAcrossDates() {
        LocalDateTime exit = ENTRY.plusDays(1).minusHours(1);
        AttendanceRecord attendance = new AttendanceRecord(WORKER_ID, ENTRY);

        assertEquals(Optional.of(exit), attendance.withExit(exit).exitAt());
    }

    @Test
    void requiresTheWorkerAndTimestamps() {
        AttendanceRecord attendance = new AttendanceRecord(WORKER_ID, ENTRY);

        assertThrows(NullPointerException.class, () -> new AttendanceRecord(null, ENTRY));
        assertThrows(NullPointerException.class, () -> new AttendanceRecord(WORKER_ID, null));
        assertThrows(NullPointerException.class, () -> attendance.withExit(null));
    }

    @Test
    void protectsARecordedExitFromReplacement() {
        AttendanceRecord attendance = new AttendanceRecord(WORKER_ID, ENTRY).withExit(ENTRY.plusHours(8));

        assertThrows(IllegalStateException.class, () -> attendance.withExit(ENTRY.plusHours(9)));
    }
}
