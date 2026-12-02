package webattendance.schedule.presentation;

import java.net.URI;
import java.time.LocalTime;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import webattendance.schedule.application.WorkScheduleNotFoundException;
import webattendance.schedule.application.WorkScheduleService;
import webattendance.schedule.domain.WorkSchedule;

@RestController
@RequestMapping("/api/v1/schedule")
public class WorkScheduleController {
    private static final String MINUTE_TIME = "(?:[01][0-9]|2[0-3]):[0-5][0-9]";
    private final WorkScheduleService workScheduleService;

    public WorkScheduleController(WorkScheduleService workScheduleService) {
        this.workScheduleService = workScheduleService;
    }

    @GetMapping
    ScheduleResponse findCurrent() {
        return workScheduleService.findCurrent().map(ScheduleResponse::from)
                .orElseThrow(WorkScheduleNotFoundException::new);
    }

    @PostMapping
    ResponseEntity<ScheduleResponse> create(@Valid @RequestBody ScheduleRequest request) {
        return ResponseEntity.created(URI.create("/api/v1/schedule"))
                .body(ScheduleResponse.from(workScheduleService.create(request.toDomain())));
    }

    @PutMapping
    ScheduleResponse update(@Valid @RequestBody ScheduleRequest request) {
        return ScheduleResponse.from(workScheduleService.update(request.toDomain()));
    }

    record ScheduleRequest(
            @NotNull @Pattern(regexp = MINUTE_TIME) String startTime,
            @NotNull @Pattern(regexp = MINUTE_TIME) String endTime) {
        WorkSchedule toDomain() {
            return new WorkSchedule(LocalTime.parse(startTime), LocalTime.parse(endTime));
        }
    }

    record ScheduleResponse(String startTime, String endTime) {
        static ScheduleResponse from(WorkSchedule schedule) {
            return new ScheduleResponse(schedule.startTime().toString(), schedule.endTime().toString());
        }
    }
}
