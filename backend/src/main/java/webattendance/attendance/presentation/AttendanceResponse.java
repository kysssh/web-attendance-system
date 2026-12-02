package webattendance.attendance.presentation;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import webattendance.attendance.application.AttendanceQueryService;
import webattendance.attendance.application.AttendanceStatus;
import webattendance.attendance.domain.AttendanceCorrection;
import webattendance.attendance.domain.MarkField;
import webattendance.presentation.HttpTimes;
import webattendance.worker.domain.WorkerType;

public record AttendanceResponse(UUID id, UUID workerId, WorkerType workerType, LocalDate date, UUID scheduleId,
                                 String formalStartTime, String formalEndTime, int toleranceMinutes,
                                 @Schema(pattern = HttpTimes.MINUTE_PATTERN) String entryAt,
                                 @Schema(pattern = HttpTimes.MINUTE_PATTERN) String exitAt,
                                 AttendanceStatus status, boolean earlyDepartureAuthorized, boolean overtimeRequested,
                                 boolean corrected, List<CorrectionResponse> corrections,
                                 @Schema(description = "Cálculos de una asistencia cerrada. Nulo mientras esté abierta.")
                                 CalculationResponse calculations) {

    public record CorrectionResponse(UUID id, MarkField field, LocalDate previousDate, String previousAt,
                                     LocalDate newDate, String newAt, String reason, Instant correctedAt,
                                     @Schema(description = "Usuario registrado en la corrección. Se omite su valor en la vista personal.")
                                     String correctedBy,
                                     @Schema(description = "UUID del actor en la vista general, nulo en correcciones anteriores a V7.")
                                     UUID correctedByUserId) {
        static CorrectionResponse from(AttendanceCorrection correction, boolean includeActor) {
            return new CorrectionResponse(correction.id(), correction.field(), correction.previousAt().toLocalDate(),
                    HttpTimes.format(correction.previousAt()), correction.newAt().toLocalDate(),
                    HttpTimes.format(correction.newAt()), correction.reason(), correction.correctedAt(),
                    includeActor ? correction.correctedBy() : null, includeActor ? correction.correctedByUserId() : null);
        }
    }

    static AttendanceResponse from(AttendanceQueryService.View view) {
        return from(view, true);
    }

    public static AttendanceResponse personal(AttendanceQueryService.View view) {
        return from(view, false);
    }

    private static AttendanceResponse from(AttendanceQueryService.View view, boolean includeActor) {
        var attendance = view.attendance();
        var marks = attendance.marks();
        var schedule = attendance.schedule();
        var corrections = view.corrections().stream().map(correction -> CorrectionResponse.from(correction, includeActor)).toList();
        return new AttendanceResponse(attendance.id(), marks.workerId(), attendance.workerType(),
                marks.entryAt().toLocalDate(), attendance.scheduleId(), schedule.startTime().toString(),
                schedule.endTime().toString(), schedule.toleranceMinutes(), HttpTimes.format(marks.entryAt()),
                HttpTimes.format(marks.exitAt().orElse(null)), marks.isOpen() ? AttendanceStatus.OPEN : AttendanceStatus.CLOSED,
                attendance.earlyDepartureAuthorized(), attendance.overtimeRequested(), !corrections.isEmpty(),
                corrections, CalculationResponse.from(view.calculations()));
    }
}
