package webattendance.user.presentation;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import webattendance.attendance.application.AttendanceQueryService;
import webattendance.attendance.presentation.AttendanceResponse;
import webattendance.schedule.application.WorkScheduleService;
import webattendance.schedule.presentation.WorkScheduleController.ScheduleResponse;
import webattendance.security.AuthenticatedUser;
import webattendance.user.application.UserService;
import webattendance.user.application.WorkerNotLinkedException;
import webattendance.worker.application.WorkerService;
import webattendance.worker.presentation.WorkerController.WorkerResponse;

@RestController
@RequestMapping(value = "/api/v1/me", produces = MediaType.APPLICATION_JSON_VALUE)
class PersonalController {
    private final WorkerService workers;
    private final WorkScheduleService schedules;
    private final AttendanceQueryService attendances;
    private final UserService users;
    private final Clock clock;

    PersonalController(WorkerService workers, WorkScheduleService schedules,
                       AttendanceQueryService attendances, UserService users, Clock clock) {
        this.workers = workers;
        this.schedules = schedules;
        this.attendances = attendances;
        this.users = users;
        this.clock = clock;
    }

    @GetMapping
    @Operation(summary = "Consultar la ficha vinculada a la cuenta autenticada")
    WorkerResponse profile(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser principal) {
        return WorkerResponse.from(workers.find(linkedWorker(principal)));
    }

    @GetMapping("/schedule")
    @Operation(summary = "Consultar el horario vigente de la ficha vinculada")
    ScheduleResponse schedule(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser principal) {
        return ScheduleResponse.from(schedules.current(linkedWorker(principal)));
    }

    @GetMapping("/attendance")
    @Operation(summary = "Consultar asistencias e inasistencias propias en un intervalo inclusivo de hasta 90 días")
    List<AttendanceResponse> list(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser principal,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                  LocalDate from,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                  LocalDate to) {
        LocalDate start = from != null ? from : (to != null ? to : LocalDate.now(clock));
        LocalDate end = to != null ? to : start;
        return attendances.forWorker(linkedWorker(principal), start, end).stream()
                .flatMap(day -> day.row().absent() ? Stream.of(AttendanceResponse.absent(day.date(), day.row()))
                        : day.row().intervals().reversed().stream().map(AttendanceResponse::personal)).toList();
    }

    @GetMapping("/attendance/{id}")
    @Operation(summary = "Consultar una asistencia propia por UUID; 404 para identificadores ajenos")
    AttendanceResponse attendance(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser principal,
                                  @PathVariable UUID id) {
        return AttendanceResponse.personal(attendances.findForWorker(id, linkedWorker(principal)));
    }

    @PatchMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cambiar la contraseña de la cuenta autenticada",
            description = "Verifica la contraseña actual y aplica la nueva de inmediato aunque la cuenta no tenga ficha.")
    @ApiResponse(responseCode = "204", description = "Contraseña actualizada")
    void changePassword(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser principal,
                        @Valid @RequestBody OwnPasswordRequest request) {
        users.changeOwnPassword(principal.account().id(), request.currentPassword(), request.newPassword());
    }

    private static UUID linkedWorker(AuthenticatedUser principal) {
        var workerId = principal.account().workerId();
        if (workerId == null) {
            throw new WorkerNotLinkedException();
        }
        return workerId;
    }

    record OwnPasswordRequest(
            @NotBlank @Size(max = 72) @Schema(format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
            String currentPassword,
            @NotBlank @Size(min = 12, max = 72) @Schema(format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
            String newPassword) {
        @Override
        public String toString() {
            return "OwnPasswordRequest[redacted]";
        }
    }
}
