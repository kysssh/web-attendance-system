package webattendance.attendance.presentation;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import webattendance.attendance.application.AttendanceQueryService;
import webattendance.attendance.application.AttendanceService;
import webattendance.attendance.domain.AttendanceCorrection;
import webattendance.attendance.domain.MarkField;
import webattendance.presentation.HttpTimes;
import webattendance.security.AuthenticatedUser;

@RestController
@RequestMapping(value = "/api/v1/attendance", produces = MediaType.APPLICATION_JSON_VALUE)
public class AttendanceController {

    public record CheckInRequest(@NotNull UUID workerId,
                                 @Pattern(regexp = HttpTimes.MINUTE_PATTERN)
                                 @Schema(description = "HH:mm en la fecha operativa. Si se omite se usa el reloj del servidor.")
                                 String at) {}

    public record CheckOutRequest(@NotNull UUID attendanceId,
                                  @Pattern(regexp = HttpTimes.MINUTE_PATTERN)
                                  @Schema(description = "HH:mm en la fecha original. Obligatorio si ya cambió el día.")
                                  String at,
                                  @Schema(defaultValue = "false") Boolean earlyDepartureAuthorized,
                                  @Schema(defaultValue = "false") Boolean overtimeRequested) {}

    public record CorrectionRequest(@NotNull MarkField field,
                                    @NotNull @Pattern(regexp = HttpTimes.MINUTE_PATTERN) String at,
                                    @NotBlank @Size(min = 1, max = AttendanceCorrection.MAX_REASON_LENGTH) String reason) {}

    private final AttendanceService marks;
    private final AttendanceQueryService queries;

    public AttendanceController(AttendanceService marks, AttendanceQueryService queries) {
        this.marks = marks;
        this.queries = queries;
    }

    @PostMapping("/check-in")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar una entrada administrativa con el horario individual")
    public AttendanceResponse checkIn(@Valid @RequestBody CheckInRequest request) {
        return AttendanceResponse.from(marks.checkIn(request.workerId(), HttpTimes.parseOptional(request.at())));
    }

    @PostMapping("/check-out")
    @Operation(summary = "Cerrar una asistencia y calcular la jornada")
    public AttendanceResponse checkOut(@Valid @RequestBody CheckOutRequest request) {
        return AttendanceResponse.from(marks.checkOut(request.attendanceId(), HttpTimes.parseOptional(request.at()),
                Boolean.TRUE.equals(request.earlyDepartureAuthorized()), Boolean.TRUE.equals(request.overtimeRequested())));
    }

    @PatchMapping("/{id}/marks")
    @Operation(summary = "Corregir una marca, registrar el motivo y recalcular con el horario histórico")
    public AttendanceResponse correct(@PathVariable UUID id, @Valid @RequestBody CorrectionRequest request,
                                      @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser principal) {
        var actor = principal.account();
        return AttendanceResponse.from(marks.correct(id, request.field(), LocalTime.parse(request.at()),
                request.reason(), actor.id(), actor.username()));
    }

    @GetMapping
    @Operation(summary = "Consultar una fila por laborador activo en la fecha o con marcaciones")
    public List<DailyAttendanceResponse> day(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return queries.day(date).stream().map(row -> DailyAttendanceResponse.from(date, row)).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar una asistencia, sus cálculos y sus correcciones")
    public AttendanceResponse find(@PathVariable UUID id) {
        return AttendanceResponse.from(queries.find(id));
    }
}
