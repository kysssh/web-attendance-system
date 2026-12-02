package webattendance.calculation.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import webattendance.attendance.domain.AttendanceRecord;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.worker.domain.WorkerType;

class AttendanceCalculatorTest {
    private static final LocalDate DAY = LocalDate.of(2026, 4, 15);
    private static final WorkSchedule SHIFT = new WorkSchedule(LocalTime.of(8, 0), LocalTime.of(17, 0));
    private final AttendanceCalculator calculator = new AttendanceCalculator(
            new EarlyDepartureCalculator(), new LateArrivalCalculator(), new OvertimeCalculator());

    @Test
    void calculatesTheAcceptanceCaseWithoutCountingExtraAsNormalTime() {
        var totals = calculator.calculate(WorkerType.ADMINISTRATIVE, SHIFT, marks("08:30", "17:40"),
                Duration.ofMinutes(45), false, true);

        assertEquals(Duration.ofMinutes(550), totals.presence());
        assertEquals(Duration.ofMinutes(505), totals.worked());
        assertEquals(Duration.ofMinutes(465), totals.normal());
        assertEquals(Duration.ofMinutes(30), totals.late());
        assertEquals(Duration.ofMinutes(30), totals.lost());
        assertEquals(Duration.ofMinutes(40), totals.potentialOvertime());
        assertEquals(Duration.ZERO, totals.recognizedOvertime());
    }

    @ParameterizedTest
    @CsvSource({"false,96,0", "true,6,90"})
    void separatesAuthorizedEarlyDepartureFromLossAndPreservesLateArrival(boolean authorized, int lost,
                                                                          int authorizedMinutes) {
        var shift = new WorkSchedule(SHIFT.startTime(), SHIFT.endTime(), 5);
        var totals = calculator.calculate(WorkerType.ADMINISTRATIVE, shift, marks("08:06", "15:30"),
                Duration.ofMinutes(45), authorized, false);

        assertEquals(Duration.ofMinutes(399), totals.worked());
        assertEquals(Duration.ofMinutes(399), totals.normal());
        assertEquals(Duration.ofMinutes(6), totals.late());
        assertEquals(Duration.ofMinutes(lost), totals.lost());
        assertEquals(Duration.ofMinutes(authorizedMinutes), totals.unworkedAuthorized());
    }

    @ParameterizedTest
    @CsvSource({"07:58,0", "08:04,0", "08:05,0", "08:06,6"})
    void toleratesTheInclusiveBoundaryWithoutAddingTimeWorked(String entry, int lateMinutes) {
        var shift = new WorkSchedule(SHIFT.startTime(), SHIFT.endTime(), 5);
        var marks = marks(entry, "17:00");
        var totals = calculator.calculate(WorkerType.TEACHER, shift, marks, Duration.ofMinutes(45), false, false);

        assertEquals(Duration.ofMinutes(lateMinutes), totals.late());
        assertEquals(Duration.between(marks.entryAt(), marks.exitAt().orElseThrow()).minusMinutes(45), totals.worked());
    }

    @Test
    void usesTheIndividualEndAndDoesNotOffsetOvertimeAgainstLoss() {
        var personal = new WorkSchedule(LocalTime.of(9, 0), LocalTime.of(18, 0), 5);
        var totals = calculator.calculate(WorkerType.LABORER, personal, marks("09:40", "21:00"),
                Duration.ofMinutes(45), false, true);

        assertEquals(Duration.ofMinutes(40), totals.lost());
        assertEquals(Duration.ofHours(3), totals.recognizedOvertime());
    }

    private AttendanceRecord marks(String entry, String exit) {
        return new AttendanceRecord(UUID.randomUUID(), DAY.atTime(LocalTime.parse(entry)))
                .withExit(DAY.atTime(LocalTime.parse(exit)));
    }
}
