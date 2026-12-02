package webattendance.attendance.presentation;

import webattendance.calculation.domain.AttendanceCalculator;

public record CalculationResponse(long presenceSeconds, long workedSeconds, long normalSeconds,
                                  long lunchDeductionSeconds, long lateSeconds, long lostSeconds,
                                  long unworkedAuthorizedSeconds, long potentialOvertimeSeconds,
                                  long recognizedOvertimeSeconds) {

    public static CalculationResponse from(AttendanceCalculator.Totals totals) {
        if (totals == null) {
            return null;
        }
        return new CalculationResponse(totals.presence().getSeconds(), totals.worked().getSeconds(),
                totals.normal().getSeconds(), totals.lunchDeduction().getSeconds(), totals.late().getSeconds(),
                totals.lost().getSeconds(), totals.unworkedAuthorized().getSeconds(),
                totals.potentialOvertime().getSeconds(), totals.recognizedOvertime().getSeconds());
    }
}
