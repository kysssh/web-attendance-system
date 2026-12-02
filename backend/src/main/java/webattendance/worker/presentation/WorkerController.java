package webattendance.worker.presentation;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import webattendance.worker.application.WorkerService;
import webattendance.worker.domain.Worker;
import webattendance.worker.domain.WorkerType;

@RestController
@RequestMapping("/api/v1/workers")
public class WorkerController {
    private final WorkerService workerService;

    public WorkerController(WorkerService workerService) {
        this.workerService = workerService;
    }

    @PostMapping
    ResponseEntity<WorkerRegistrationResponse> register(@Valid @RequestBody WorkerRequest request) {
        var registration = workerService.register(request.name(), request.type());
        var worker = registration.worker();
        return ResponseEntity.created(URI.create("/api/v1/workers/" + worker.id()))
                .cacheControl(CacheControl.noStore())
                .body(new WorkerRegistrationResponse(worker.id(), worker.name(), worker.type(),
                        registration.initialPassword()));
    }

    @GetMapping
    List<WorkerResponse> list() {
        return workerService.list().stream().map(WorkerResponse::from).toList();
    }

    @GetMapping("/{id}")
    WorkerResponse find(@PathVariable UUID id) {
        return WorkerResponse.from(workerService.find(id));
    }

    record WorkerRequest(@NotBlank @Size(max = Worker.MAX_NAME_LENGTH) String name, @NotNull WorkerType type) {
    }

    record WorkerResponse(UUID id, String name, WorkerType type) {
        static WorkerResponse from(Worker worker) {
            return new WorkerResponse(worker.id(), worker.name(), worker.type());
        }
    }

    record WorkerRegistrationResponse(UUID id, String name, WorkerType type, String initialPassword) {
        @Override
        public String toString() {
            return "WorkerRegistrationResponse[id=" + id + ", name=" + name + ", type=" + type + "]";
        }
    }
}
