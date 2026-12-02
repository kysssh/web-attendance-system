package webattendance.attendance.presentation;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import webattendance.attendance.application.AttendanceDayRow;
import webattendance.attendance.application.AttendanceStatus;
import webattendance.presentation.HttpTimes;
import webattendance.worker.domain.WorkerType;

public record DailyAttendanceResponse(
        LocalDate date, UUID workerId, String firstNames, String lastNames, String legacyName, WorkerType workerType,
        UUID scheduleId, String formalStartTime, String formalEndTime, Integer toleranceMinutes,
        UUID attendanceId, List<UUID> attendanceIds,
        @Schema(pattern = HttpTimes.MINUTE_PATTERN) String entryAt,
        @Schema(pattern = HttpTimes.MINUTE_PATTERN) String exitAt,
        AttendanceStatus status, boolean earlyDepartureAuthorized, boolean overtimeRequested, boolean corrected,
        @Schema(description = "Indica que la jornada heredada tiene varios intervalos y requiere revisión.") boolean requiresReview,
        @Schema(description = "Nulo en jornadas abiertas, sin entrada no clasificadas como inasistencia o con varios intervalos heredados.")
        CalculationResponse calculations, boolean absent, boolean justified) {

    public static DailyAttendanceResponse from(LocalDate date, AttendanceDayRow row) {
        var schedule = row.schedule();
        var worker = row.worker();
        return new DailyAttendanceResponse(date, worker.id(), worker.firstNames(), worker.lastNames(),
                worker.legacyName(), row.workerType(), row.scheduleId(), schedule == null ? null : schedule.startTime().toString(),
                schedule == null ? null : schedule.endTime().toString(), schedule == null ? null : schedule.toleranceMinutes(),
                row.attendanceId(), row.attendanceIds(), HttpTimes.format(row.entryAt()), HttpTimes.format(row.exitAt()),
                row.status(), row.earlyDepartureAuthorized(), row.overtimeRequested(), row.corrected(), row.requiresReview(),
                CalculationResponse.from(row.calculations()), row.absent(), row.justified());
    }
}
