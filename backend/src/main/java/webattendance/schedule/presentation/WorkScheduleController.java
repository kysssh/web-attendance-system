package webattendance.schedule.presentation;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import webattendance.presentation.HttpTimes;
import webattendance.schedule.application.WorkScheduleService;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.schedule.domain.WorkScheduleVersion;

@RestController
@RequestMapping(value = "/api/v1/workers/{id}/schedule", produces = MediaType.APPLICATION_JSON_VALUE)
public class WorkScheduleController {
    private final WorkScheduleService schedules;

    public WorkScheduleController(WorkScheduleService schedules) {
        this.schedules = schedules;
    }

    @GetMapping
    @Operation(summary = "Consultar el horario vigente en la fecha operativa")
    ScheduleResponse current(@PathVariable UUID id) {
        return ScheduleResponse.from(schedules.current(id));
    }

    @PutMapping
    @Operation(summary = "Asignar una versión individual con vigencia desde hoy o desde una fecha futura")
    ScheduleResponse assign(@PathVariable UUID id, @Valid @RequestBody ScheduleRequest request) {
        return ScheduleResponse.from(schedules.assign(id, request.toDomain(), request.effectiveFrom()));
    }

    @GetMapping("/history")
    @Operation(summary = "Consultar versiones anteriores, actuales, futuras y sustituidas")
    List<ScheduleResponse> history(@PathVariable UUID id) {
        return schedules.history(id).stream().map(ScheduleResponse::from).toList();
    }

    record ScheduleRequest(
            @NotNull @Pattern(regexp = HttpTimes.MINUTE_PATTERN) String startTime,
            @NotNull @Pattern(regexp = HttpTimes.MINUTE_PATTERN) String endTime,
            @NotNull @Min(0) @Max(WorkSchedule.MAX_TOLERANCE_MINUTES) Integer toleranceMinutes,
            @NotNull LocalDate effectiveFrom) {
        WorkSchedule toDomain() {
            return new WorkSchedule(LocalTime.parse(startTime), LocalTime.parse(endTime), toleranceMinutes);
        }
    }

    public record ScheduleResponse(UUID id, UUID workerId, String startTime, String endTime, int toleranceMinutes,
                            LocalDate effectiveFrom, boolean superseded) {
        public static ScheduleResponse from(WorkScheduleVersion version) {
            var schedule = version.schedule();
            return new ScheduleResponse(version.id(), version.workerId(), schedule.startTime().toString(),
                    schedule.endTime().toString(), schedule.toleranceMinutes(), version.effectiveFrom(),
                    version.superseded());
        }
    }
}
