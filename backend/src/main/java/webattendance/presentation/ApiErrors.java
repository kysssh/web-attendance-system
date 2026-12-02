package webattendance.presentation;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import webattendance.attendance.application.AttendanceConflictException;
import webattendance.attendance.application.AttendanceNotFoundException;
import webattendance.justification.application.JustificationConflictException;
import webattendance.justification.application.JustificationNotFoundException;
import webattendance.schedule.application.ScheduleConflictException;
import webattendance.schedule.application.WorkScheduleNotFoundException;
import webattendance.user.application.UserConflictException;
import webattendance.user.application.UserNotFoundException;
import webattendance.user.application.WorkerNotLinkedException;
import webattendance.worker.application.WorkerNotFoundException;

/** Traduce resultados de aplicación a errores HTTP sin revelar detalles del almacenamiento. */
@RestControllerAdvice
class ApiErrors extends ResponseEntityExceptionHandler {

    @ExceptionHandler({WorkScheduleNotFoundException.class, AttendanceNotFoundException.class,
            WorkerNotFoundException.class, UserNotFoundException.class, WorkerNotLinkedException.class,
            JustificationNotFoundException.class})
    ProblemDetail missing(RuntimeException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler({ScheduleConflictException.class, AttendanceConflictException.class, UserConflictException.class,
            JustificationConflictException.class})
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
