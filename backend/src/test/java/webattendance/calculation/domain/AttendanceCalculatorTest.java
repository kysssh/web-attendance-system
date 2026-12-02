package webattendance.calculation.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import webattendance.attendance.domain.AttendanceRecord;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.worker.domain.WorkerType;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AttendanceCalculatorTest {

    private static final LocalDate DAY = LocalDate.of(2026, 4, 15);
    private static final WorkSchedule SHIFT = new WorkSchedule(LocalTime.of(8, 0), LocalTime.of(17, 0));
    private final AttendanceCalculator calculator = new AttendanceCalculator(
            new EarlyDepartureCalculator(), new OvertimeCalculator(OvertimeCalculator.Recognition.FULL), new LunchPolicy());

    @Test
    void keepsEarlyDepartureIndependentOfTheProvisionalLunchAndOvertime() {
        var marks = new AttendanceRecord(UUID.randomUUID(), DAY.atTime(8, 0)).withExit(DAY.atTime(16, 0));
        var totals = calculator.calculate(WorkerType.ADMINISTRATIVE, SHIFT, marks, Duration.ofMinutes(45));

        assertEquals(Duration.ofHours(8), totals.presence());
        assertEquals(Duration.ofMinutes(435), totals.computable());
        assertEquals(Duration.ofHours(1), totals.earlyDeparture());
        assertEquals(Duration.ZERO, totals.overtime().potential());
        assertEquals(LunchPolicy.Status.PROVISIONAL_PARTIAL, totals.lunchStatus());
    }

    @Test
    void calculatesFullShiftLunchAndEligibleOvertimeSeparately() {
        var marks = new AttendanceRecord(UUID.randomUUID(), DAY.atTime(8, 0)).withExit(DAY.atTime(19, 0));
        var totals = calculator.calculate(WorkerType.ADMINISTRATIVE, SHIFT, marks, Duration.ofMinutes(45));

        assertEquals(Duration.ofHours(11), totals.presence());
        assertEquals(Duration.ofMinutes(615), totals.computable());
        assertEquals(Duration.ZERO, totals.earlyDeparture());
        assertEquals(Duration.ofHours(2), totals.overtime().recognized());
        assertEquals(LunchPolicy.Status.APPLIED, totals.lunchStatus());
    }
}
