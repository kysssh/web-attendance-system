package webattendance.calculation.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

import webattendance.attendance.domain.AttendanceRecord;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.worker.domain.WorkerType;

/** Combina resultados de asistencia independientes con el descuento histórico de refrigerio. */
public final class AttendanceCalculator {

    public record Totals(Duration presence, Duration computable, Duration lunchDeduction,
                         LunchPolicy.Status lunchStatus, Duration earlyDeparture,
                         OvertimeCalculator.Result overtime) {}

    private final EarlyDepartureCalculator earlyDeparture;
    private final OvertimeCalculator overtime;
    private final LunchPolicy lunch;

    public AttendanceCalculator(EarlyDepartureCalculator earlyDeparture, OvertimeCalculator overtime,
                                LunchPolicy lunch) {
        this.earlyDeparture = Objects.requireNonNull(earlyDeparture);
        this.overtime = Objects.requireNonNull(overtime);
        this.lunch = Objects.requireNonNull(lunch);
    }

    public Totals calculate(WorkerType workerType, WorkSchedule schedule, AttendanceRecord marks,
                            Duration lunchDeduction) {
        LocalDateTime actualExit = marks.exitAt().orElseThrow();
        LocalDate date = marks.entryAt().toLocalDate();
        LocalDateTime formalExit = date.atTime(schedule.endTime());
        Duration presence = Duration.between(marks.entryAt(), actualExit);
        if (lunchDeduction.isNegative() || lunchDeduction.compareTo(presence) > 0) {
            throw new IllegalArgumentException("El refrigerio no puede superar el tiempo de permanencia.");
        }
        boolean completeShift = !marks.entryAt().isAfter(date.atTime(schedule.startTime()))
                && !actualExit.isBefore(formalExit);
        return new Totals(presence, presence.minus(lunchDeduction), lunchDeduction,
                lunch.status(completeShift, lunchDeduction), earlyDeparture.calculate(formalExit, actualExit),
                overtime.calculate(workerType, formalExit, actualExit));
    }
}
