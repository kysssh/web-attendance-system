package webattendance.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;

final class SecurityProblems {
    private SecurityProblems() {
    }

    static void authenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                      AuthenticationException exception) throws IOException {
        if (exception instanceof LoginThrottledException throttled) {
            response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(throttled.retryAfterSeconds()));
            write(response, HttpStatus.TOO_MANY_REQUESTS.value(),
                    "Demasiados intentos", "Espera el tiempo indicado antes de volver a intentarlo.");
            return;
        }
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"Asistencia\", charset=\"UTF-8\"");
        write(response, HttpServletResponse.SC_UNAUTHORIZED,
                "Autenticación requerida", "Presenta credenciales válidas.");
    }

    static void forbidden(HttpServletResponse response) throws IOException {
        write(response, HttpServletResponse.SC_FORBIDDEN,
                "Acceso denegado", "Tu cuenta no tiene permiso para esta operación.");
    }

    static void requestHeaderRequired(HttpServletResponse response) throws IOException {
        write(response, HttpServletResponse.SC_FORBIDDEN,
                "Solicitud sin autorización de origen", "Incluye la cabecera X-Attendance-Request con valor 1.");
    }

    private static void write(HttpServletResponse response, int status, String title, String detail)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        // Los títulos y detalles son constantes, sin datos provenientes de la solicitud.
        response.getWriter().write("""
                {"type":"about:blank","status":%d,"title":"%s","detail":"%s"}
                """.formatted(status, title, detail));
    }
}
