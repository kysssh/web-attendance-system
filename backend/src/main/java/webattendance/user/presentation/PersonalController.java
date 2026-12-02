package webattendance.user.presentation;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import webattendance.attendance.application.AttendanceQueryService;
import webattendance.attendance.presentation.AttendanceResponse;
import webattendance.schedule.application.WorkScheduleService;
import webattendance.schedule.presentation.WorkScheduleController.ScheduleResponse;
import webattendance.security.AuthenticatedUser;
import webattendance.worker.application.WorkerService;
import webattendance.worker.presentation.WorkerController.WorkerResponse;

@RestController
@RequestMapping(value = "/api/v1/me", produces = MediaType.APPLICATION_JSON_VALUE)
class PersonalController {
    private final WorkerService workers;
    private final WorkScheduleService schedules;
    private final AttendanceQueryService attendances;
    private final Clock clock;

    PersonalController(WorkerService workers, WorkScheduleService schedules,
                       AttendanceQueryService attendances, Clock clock) {
        this.workers = workers;
        this.schedules = schedules;
        this.attendances = attendances;
        this.clock = clock;
    }

    @GetMapping
    @Operation(summary = "Consultar la ficha vinculada a la cuenta WORKER")
    WorkerResponse profile(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser principal) {
        return WorkerResponse.from(workers.find(principal.account().workerId()));
    }

    @GetMapping("/schedule")
    @Operation(summary = "Consultar el horario vigente de la ficha vinculada")
    ScheduleResponse schedule(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser principal) {
        return ScheduleResponse.from(schedules.current(principal.account().workerId()));
    }

    @GetMapping("/attendance")
    @Operation(summary = "Consultar solo las asistencias propias en un intervalo inclusivo de hasta 90 días")
    List<AttendanceResponse> list(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser principal,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                  LocalDate from,
                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                  LocalDate to) {
        LocalDate start = from != null ? from : (to != null ? to : LocalDate.now(clock));
        LocalDate end = to != null ? to : start;
        return attendances.forWorker(principal.account().workerId(), start, end).stream()
                .map(AttendanceResponse::personal).toList();
    }

    @GetMapping("/attendance/{id}")
    @Operation(summary = "Consultar una asistencia propia por UUID; 404 para identificadores ajenos")
    AttendanceResponse attendance(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser principal,
                                  @PathVariable UUID id) {
        return AttendanceResponse.personal(attendances.findForWorker(id, principal.account().workerId()));
    }
}
