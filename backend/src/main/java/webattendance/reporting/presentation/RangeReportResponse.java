package webattendance.reporting.presentation;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import io.swagger.v3.oas.annotations.media.Schema;

import webattendance.attendance.presentation.DailyAttendanceResponse;
import webattendance.reporting.application.RangeReportService.Metrics;
import webattendance.reporting.application.RangeReportService.Report;
import webattendance.reporting.application.RangeReportService.View;
import webattendance.worker.domain.WorkerType;

@Schema(oneOf = {RangeReportResponse.Summary.class, RangeReportResponse.Detail.class})
sealed interface RangeReportResponse {
    record Summary(LocalDate from, LocalDate to, long workdays, List<SummaryRow> rows, Metrics totals)
            implements RangeReportResponse {}
    record SummaryRow(UUID workerId, String firstNames, String lastNames, String legacyName, WorkerType workerType,
                      @JsonUnwrapped Metrics metrics) {}
    record Detail(LocalDate from, LocalDate to, long workdays, List<DailyAttendanceResponse> rows, Metrics totals)
            implements RangeReportResponse {}

    static RangeReportResponse from(Report report, View view) {
        var totals = report.totals();
        if (view == View.detail) {
            return new Detail(report.from(), report.to(), report.workdays(), report.rows().stream()
                    .map(day -> DailyAttendanceResponse.from(day.date(), day.row())).toList(), totals);
        }
        return new Summary(report.from(), report.to(), report.workdays(), report.workers().stream()
                .map(summary -> {
                    var worker = summary.worker();
                    return new SummaryRow(worker.id(), worker.firstNames(), worker.lastNames(), worker.legacyName(),
                            summary.workerType(), summary.metrics());
                }).toList(), totals);
    }
}
