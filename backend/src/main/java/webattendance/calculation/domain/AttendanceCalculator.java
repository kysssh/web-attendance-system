package webattendance.calculation.domain;

import java.time.Duration;
import java.time.LocalDateTime;

import webattendance.attendance.domain.AttendanceRecord;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.worker.domain.WorkerType;

/** Consolida las duraciones sin compensar pérdidas con horas extras. */
public final class AttendanceCalculator {

    public record Totals(Duration presence, Duration worked, Duration normal, Duration lunchDeduction,
                         Duration late, Duration lost, Duration unworkedAuthorized,
                         Duration potentialOvertime, Duration recognizedOvertime) {

        public static Totals zero() {
            return new Totals(Duration.ZERO, Duration.ZERO, Duration.ZERO, Duration.ZERO, Duration.ZERO,
                    Duration.ZERO, Duration.ZERO, Duration.ZERO, Duration.ZERO);
        }

        public Totals plus(Totals other) {
            return new Totals(presence.plus(other.presence), worked.plus(other.worked), normal.plus(other.normal),
                    lunchDeduction.plus(other.lunchDeduction), late.plus(other.late), lost.plus(other.lost),
                    unworkedAuthorized.plus(other.unworkedAuthorized), potentialOvertime.plus(other.potentialOvertime),
                    recognizedOvertime.plus(other.recognizedOvertime));
        }
    }

    private final EarlyDepartureCalculator earlyDeparture;
    private final LateArrivalCalculator lateArrival;
    private final OvertimeCalculator overtime;

    public AttendanceCalculator(EarlyDepartureCalculator earlyDeparture, LateArrivalCalculator lateArrival,
                                OvertimeCalculator overtime) {
        this.earlyDeparture = earlyDeparture;
        this.lateArrival = lateArrival;
        this.overtime = overtime;
    }

    public Duration late(WorkSchedule schedule, AttendanceRecord marks) {
        var entry = marks.entryAt();
        return lateArrival.calculate(entry.toLocalDate().atTime(schedule.startTime()), entry,
                schedule.toleranceMinutes());
    }

    public Totals calculate(WorkerType workerType, WorkSchedule schedule, AttendanceRecord marks,
                            Duration lunch, boolean earlyDepartureAuthorized, boolean overtimeRequested) {
        LocalDateTime entry = marks.entryAt();
        LocalDateTime exit = marks.exitAt().orElseThrow();
        LocalDateTime formalStart = entry.toLocalDate().atTime(schedule.startTime());
        LocalDateTime formalEnd = entry.toLocalDate().atTime(schedule.endTime());
        Duration presence = Duration.between(entry, exit);
        if (lunch.isNegative() || lunch.compareTo(presence) > 0) {
            throw new IllegalArgumentException("El refrigerio no puede superar la permanencia.");
        }

        LocalDateTime normalStart = entry.isAfter(formalStart) ? entry : formalStart;
        LocalDateTime normalEnd = exit.isBefore(formalEnd) ? exit : formalEnd;
        Duration normal = Duration.between(normalStart, normalEnd).minus(lunch);
        Duration late = late(schedule, marks);
        Duration early = earlyDeparture.calculate(formalEnd, exit);
        var extra = overtime.calculate(workerType, formalEnd, exit, overtimeRequested);

        return new Totals(presence, presence.minus(lunch), normal.isNegative() ? Duration.ZERO : normal, lunch, late,
                earlyDepartureAuthorized ? late : late.plus(early),
                earlyDepartureAuthorized ? early : Duration.ZERO, extra.potential(), extra.recognized());
    }
}
