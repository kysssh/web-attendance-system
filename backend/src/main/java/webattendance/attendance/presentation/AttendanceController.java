package webattendance.attendance.presentation;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import webattendance.attendance.application.AttendanceService;

@RestController
@RequestMapping("/api/v1/attendance")
public class AttendanceController {

    public record CheckOutRequest(UUID attendanceId) {}

    private final AttendanceService service;

    public AttendanceController(AttendanceService service) {
        this.service = service;
    }

    @PostMapping("/check-in")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar la entrada del trabajador autenticado")
    public AttendanceResponse checkIn(Principal principal) {
        return AttendanceResponse.from(service.checkIn(UUID.fromString(principal.getName())));
    }

    @PostMapping("/check-out")
    @Operation(summary = "Registrar y validar la salida como administrador")
    public AttendanceResponse checkOut(@RequestBody CheckOutRequest request) {
        if (request.attendanceId() == null) {
            throw new IllegalArgumentException("attendanceId es obligatorio.");
        }
        return AttendanceResponse.from(service.checkOut(request.attendanceId()));
    }

    @GetMapping
    @Operation(summary = "Consultar el historial de asistencia como administrador")
    public List<AttendanceResponse> list() {
        return service.list().stream().map(AttendanceResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar una asistencia y sus cálculos como administrador")
    public AttendanceResponse find(@PathVariable UUID id) {
        return AttendanceResponse.from(service.find(id));
    }
}
