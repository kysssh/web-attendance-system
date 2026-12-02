package webattendance.worker.presentation;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import webattendance.worker.application.WorkerService;
import webattendance.worker.domain.Worker;
import webattendance.worker.domain.WorkerType;

@RestController
@RequestMapping(value = "/api/v1/workers", produces = MediaType.APPLICATION_JSON_VALUE)
public class WorkerController {
    private final WorkerService workers;

    public WorkerController(WorkerService workers) {
        this.workers = workers;
    }

    @PostMapping
    @Operation(summary = "Registrar un laborador y generar su UUID")
    @ApiResponse(responseCode = "201", description = "Ficha registrada",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = WorkerResponse.class)),
            headers = @Header(name = HttpHeaders.LOCATION, description = "Ruta de la ficha", schema = @Schema(type = "string")))
    ResponseEntity<WorkerResponse> register(@Valid @RequestBody WorkerRequest request) {
        var worker = workers.register(request.firstNames(), request.lastNames(), request.type(), request.dni(),
                request.active());
        return ResponseEntity.created(URI.create("/api/v1/workers/" + worker.id())).body(WorkerResponse.from(worker));
    }

    @GetMapping
    @Operation(summary = "Listar las fichas activas e inactivas")
    List<WorkerResponse> list() {
        return workers.list().stream().map(WorkerResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar una ficha por UUID")
    WorkerResponse find(@PathVariable UUID id) {
        return WorkerResponse.from(workers.find(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Editar la ficha o cambiar su estado conservando el UUID")
    WorkerResponse update(@PathVariable UUID id, @Valid @RequestBody WorkerRequest request) {
        return WorkerResponse.from(workers.update(id, request.firstNames(), request.lastNames(),
                request.type(), request.dni(), request.active()));
    }

    record WorkerRequest(
            @NotBlank @Size(max = Worker.MAX_NAME_LENGTH) String firstNames,
            @NotBlank @Size(max = Worker.MAX_NAME_LENGTH) String lastNames,
            @NotNull WorkerType type,
            @Pattern(regexp = Worker.DNI_PATTERN) String dni,
            @Schema(description = "Por defecto true al crear. Si se omite al editar, conserva el estado.") Boolean active) {}

    public record WorkerResponse(UUID id, String firstNames, String lastNames, WorkerType type, String dni, boolean active,
                          @Schema(description = "Nombre original conservado de una ficha migrada.") String legacyName) {
        public static WorkerResponse from(Worker worker) {
            return new WorkerResponse(worker.id(), worker.firstNames(), worker.lastNames(), worker.type(),
                    worker.dni(), worker.active(), worker.legacyName());
        }
    }
}
