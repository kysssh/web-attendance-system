package webattendance.justification.presentation;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import webattendance.justification.application.DocumentValidator;
import webattendance.justification.application.JustificationService;
import webattendance.justification.application.JustificationService.EligibleIncident;
import webattendance.justification.domain.Incident.Kind;
import webattendance.justification.domain.Justification.Decision;
import webattendance.justification.domain.Justification.Status;
import webattendance.security.AuthenticatedUser;

@RestController
class JustificationController {
    private static final String ALL = "/api/v1/justifications";
    private static final String MINE = "/api/v1/me/justifications";

    record DecisionRequest(@NotNull Decision decision, @Size(max = 1000) String comment) {}

    @Schema(requiredProperties = {"date", "kind", "reason", "file"})
    record JustificationForm(LocalDate date, Kind kind, @Size(min = 1, max = 1000) String reason,
                             @Schema(type = "string", format = "binary") MultipartFile file) {}

    private final JustificationService service;
    private final DocumentValidator documents;

    JustificationController(JustificationService service, DocumentValidator documents) {
        this.service = service;
        this.documents = documents;
    }

    @GetMapping(MINE)
    @Operation(summary = "Consultar las justificaciones de la ficha vinculada")
    List<JustificationResponse> mine(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user) {
        return service.own(user.account()).stream().map(JustificationResponse::from).toList();
    }

    @GetMapping("/api/v1/me/justifiable")
    @Operation(summary = "Consultar incidencias propias que aún pueden justificarse",
            description = "Rango inclusivo de hasta 90 días. Sin parámetros, abarca los últimos 90 días hasta hoy.")
    List<EligibleIncident> eligible(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.eligible(user.account(), from, to);
    }

    @PostMapping(value = MINE, consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Presentar una justificación propia", requestBody =
            @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
                    content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                            schema = @Schema(implementation = JustificationForm.class))))
    @ApiResponse(responseCode = "201", description = "Justificación registrada",
            headers = @Header(name = HttpHeaders.LOCATION, description = "Ruta de la justificación",
                    schema = @Schema(type = "string", format = "uri-reference")),
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = JustificationResponse.class)))
    @ApiResponse(responseCode = "413", description = "El archivo supera el límite de carga",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(ref = "#/components/schemas/AttendanceProblem")))
    ResponseEntity<JustificationResponse> submit(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user,
            @Parameter(hidden = true) @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(hidden = true) @RequestParam Kind kind, @Parameter(hidden = true) @RequestParam String reason,
            @Parameter(hidden = true) @RequestPart MultipartFile file) throws IOException {
        var request = service.submit(user.account(), date, kind, reason,
                documents.validate(file.getOriginalFilename(), file.getBytes()));
        return ResponseEntity.created(URI.create(ALL + "/" + request.id())).body(JustificationResponse.from(request));
    }

    @GetMapping(ALL)
    @Operation(summary = "Consultar justificaciones generales con filtros opcionales")
    List<JustificationResponse> searchJustifications(@RequestParam(required = false) Status status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID workerId) {
        return service.list(status, from, to, workerId).stream().map(JustificationResponse::from).toList();
    }

    @GetMapping(ALL + "/{id}")
    @Operation(summary = "Consultar una justificación general o propia")
    JustificationResponse getJustification(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user) {
        return JustificationResponse.from(service.visible(id, user.account()));
    }

    @GetMapping(value = ALL + "/{id}/document", produces = {"application/pdf", "image/jpeg", "image/png"})
    @Operation(summary = "Descargar el adjunto con los mismos permisos que su justificación")
    ResponseEntity<byte[]> document(@PathVariable UUID id,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user) {
        var doc = service.download(id, user.account());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(doc.name(), StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(doc.contentType())).body(doc.bytes());
    }

    @PatchMapping(ALL + "/{id}/admit")
    @Operation(summary = "Admitir una solicitud fuera de plazo y pasarla a revisión")
    JustificationResponse admit(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user) {
        return JustificationResponse.from(service.admit(id, user.account()));
    }

    @PatchMapping(ALL + "/{id}/decision")
    @Operation(summary = "Aprobar o rechazar una solicitud en revisión")
    JustificationResponse decide(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody DecisionRequest request) {
        return JustificationResponse.from(service.decide(id, user.account(), request.decision(), request.comment()));
    }
}
