package webattendance.reporting.presentation;

import java.time.LocalDate;
import java.util.List;

import webattendance.attendance.presentation.CalculationResponse;
import webattendance.attendance.presentation.DailyAttendanceResponse;
import webattendance.reporting.application.DailyReportService;

public record DailyReportResponse(LocalDate date, List<DailyAttendanceResponse> rows, CalculationResponse totals,
                                  int finalizedRows, int pendingRows) {

    static DailyReportResponse from(DailyReportService.Report report) {
        return new DailyReportResponse(report.date(), report.rows().stream()
                .map(row -> DailyAttendanceResponse.from(report.date(), row)).toList(),
                CalculationResponse.from(report.totals()), report.finalizedRows(), report.pendingRows());
    }
}
