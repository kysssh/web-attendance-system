package webattendance.reporting.application;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import webattendance.attendance.application.AttendanceDayRow;
import webattendance.attendance.application.AttendanceQueryService;
import webattendance.attendance.application.AttendanceQueryService.DatedRow;
import webattendance.attendance.application.AttendanceStatus;
import webattendance.policy.domain.LaborPolicies;
import webattendance.worker.domain.Worker;
import webattendance.worker.domain.WorkerType;

@Service
public class RangeReportService {
    public enum View {
        summary, detail
    }

    public record Report(LocalDate from, LocalDate to, long workdays, List<DatedRow> rows) {
        public List<WorkerSummary> workers() {
            Map<UUID, List<DatedRow>> grouped = rows.stream().collect(Collectors.groupingBy(
                    day -> day.row().worker().id(), LinkedHashMap::new, Collectors.toList()));
            return grouped.values().stream().map(days -> {
                var last = days.getLast().row();
                return new WorkerSummary(last.worker(), last.workerType(), Metrics.sum(days));
            }).toList();
        }

        public Metrics totals() {
            return Metrics.sum(rows);
        }
    }

    public record WorkerSummary(Worker worker, WorkerType workerType, Metrics metrics) {}

    public record Metrics(long closedDays, long openDays, long absentDays, long lateCount,
                          long justifiedAbsences, long justifiedLateCount, long workedSeconds, long normalSeconds,
                          long recognizedOvertimeSeconds, long unrequestedOvertimeSeconds, long lostSeconds,
                          long unworkedAuthorizedSeconds) {
        private static Metrics sum(List<DatedRow> days) {
            return days.stream().map(day -> from(day.row())).reduce(new Metrics(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
                    Metrics::plus);
        }

        private static Metrics from(AttendanceDayRow row) {
            var totals = row.calculations();
            long closed = row.status() == AttendanceStatus.CLOSED ? 1 : 0;
            long open = row.status() == AttendanceStatus.OPEN ? 1 : 0;
            long absent = row.absent() ? 1 : 0;
            long late = row.late() ? 1 : 0;
            long justifiedAbsence = row.justified() ? absent : 0;
            long justifiedLate = row.justified() ? late : 0;
            if (totals == null) {
                return new Metrics(closed, open, absent, late, justifiedAbsence, justifiedLate, 0, 0, 0, 0, 0, 0);
            }
            return new Metrics(closed, open, absent, late, justifiedAbsence, justifiedLate,
                    totals.worked().toSeconds(), totals.normal().toSeconds(), totals.recognizedOvertime().toSeconds(),
                    totals.potentialOvertime().minus(totals.recognizedOvertime()).toSeconds(),
                    totals.lost().toSeconds(), totals.unworkedAuthorized().toSeconds());
        }

        private Metrics plus(Metrics other) {
            return new Metrics(closedDays + other.closedDays, openDays + other.openDays, absentDays + other.absentDays,
                    lateCount + other.lateCount, justifiedAbsences + other.justifiedAbsences,
                    justifiedLateCount + other.justifiedLateCount, workedSeconds + other.workedSeconds,
                    normalSeconds + other.normalSeconds, recognizedOvertimeSeconds + other.recognizedOvertimeSeconds,
                    unrequestedOvertimeSeconds + other.unrequestedOvertimeSeconds, lostSeconds + other.lostSeconds,
                    unworkedAuthorizedSeconds + other.unworkedAuthorizedSeconds);
        }
    }

    private final AttendanceQueryService attendance;

    public RangeReportService(AttendanceQueryService attendance) {
        this.attendance = attendance;
    }

    public Report range(LocalDate from, LocalDate to, WorkerType type) {
        var rows = attendance.range(from, to).stream()
                .filter(day -> LaborPolicies.isWorkday(day.date()) || !day.row().intervals().isEmpty())
                .filter(day -> type == null || type == day.row().workerType()).toList();
        long workdays = from.datesUntil(to.plusDays(1)).filter(LaborPolicies::isWorkday).count();
        return new Report(from, to, workdays, rows);
    }

    public Report day(LocalDate date) {
        var rows = attendance.day(date).stream().map(row -> new DatedRow(date, row)).toList();
        return new Report(date, date, LaborPolicies.isWorkday(date) ? 1 : 0, rows);
    }
}
