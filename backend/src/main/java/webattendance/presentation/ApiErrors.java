package webattendance.presentation;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import webattendance.attendance.application.AttendanceConflictException;
import webattendance.attendance.application.AttendanceNotFoundException;
import webattendance.schedule.application.WorkScheduleAlreadyExistsException;
import webattendance.schedule.application.WorkScheduleNotFoundException;
import webattendance.worker.application.WorkerNotFoundException;

/** Traduce resultados de aplicación a errores HTTP sin revelar detalles del almacenamiento. */
@RestControllerAdvice
class ApiErrors extends ResponseEntityExceptionHandler {

    @ExceptionHandler({WorkScheduleNotFoundException.class, AttendanceNotFoundException.class, WorkerNotFoundException.class})
    ProblemDetail missing(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler({WorkScheduleAlreadyExistsException.class, AttendanceConflictException.class})
    ProblemDetail conflict(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail invalid(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail integrity() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "La operación entra en conflicto con los datos existentes.");
    }
}
