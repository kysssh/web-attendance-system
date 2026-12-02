package webattendance.reporting.application;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;

import webattendance.attendance.application.AttendanceDayRow;
import webattendance.attendance.application.AttendanceQueryService;
import webattendance.calculation.domain.AttendanceCalculator;

@Service
public class DailyReportService {

    public record Report(LocalDate date, List<AttendanceDayRow> rows, AttendanceCalculator.Totals totals,
                         int finalizedRows, int pendingRows) {}

    private final AttendanceQueryService queries;

    public DailyReportService(AttendanceQueryService queries) {
        this.queries = queries;
    }

    public Report daily(LocalDate date) {
        var rows = queries.day(date);
        var results = rows.stream().map(AttendanceDayRow::calculations).filter(Objects::nonNull).toList();
        var totals = results.stream().reduce(AttendanceCalculator.Totals.zero(), AttendanceCalculator.Totals::plus);
        return new Report(date, rows, totals, results.size(), rows.size() - results.size());
    }
}
