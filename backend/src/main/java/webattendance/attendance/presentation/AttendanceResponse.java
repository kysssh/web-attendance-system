package webattendance.attendance.presentation;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;
import webattendance.attendance.application.AttendanceService;
import webattendance.attendance.domain.Attendance;
import webattendance.calculation.domain.AttendanceCalculator;
import webattendance.calculation.domain.LunchPolicy;
import webattendance.calculation.domain.OvertimeCalculator;
import webattendance.worker.domain.WorkerType;

public record AttendanceResponse(UUID id, UUID workerId, WorkerType workerType,
                                 LocalTime formalStartTime, LocalTime formalEndTime,
                                 LocalDateTime entryAt, LocalDateTime exitAt,
                                 @Schema(description = "Resultado de la asistencia cerrada. Null si continúa abierta.")
                                 Calculations calculations) {

    public record Calculations(long presenceSeconds, long computableSeconds, long lunchDeductionSeconds,
                               LunchPolicy.Status lunchStatus, long earlyDepartureSeconds,
                               long potentialOvertimeSeconds,
                               @Schema(description = "Segundos reconocidos. Null cuando la política está pendiente.")
                               Long recognizedOvertimeSeconds,
                               OvertimeCalculator.Status overtimeStatus, OvertimeCalculator.AppliedPolicy overtimePolicy) {}

    static AttendanceResponse from(AttendanceService.View view) {
        Attendance attendance = view.attendance();
        AttendanceCalculator.Totals totals = view.calculations();
        Calculations results = null;
        if (totals != null) {
            OvertimeCalculator.Result overtime = totals.overtime();
            Duration recognized = overtime.recognized();
            results = new Calculations(totals.presence().getSeconds(), totals.computable().getSeconds(),
                    totals.lunchDeduction().getSeconds(), totals.lunchStatus(), totals.earlyDeparture().getSeconds(),
                    overtime.potential().getSeconds(), recognized == null ? null : recognized.getSeconds(),
                    overtime.status(), overtime.policy());
        }
        return new AttendanceResponse(attendance.id(), attendance.marks().workerId(), attendance.workerType(),
                attendance.schedule().startTime(), attendance.schedule().endTime(), attendance.marks().entryAt(),
                attendance.marks().exitAt().orElse(null), results);
    }
}
