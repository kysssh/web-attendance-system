package webattendance.security;

import java.io.IOException;
import java.util.Set;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Exige una cabecera no permitida en solicitudes simples de navegador para impedir escrituras
 * iniciadas desde páginas ajenas usando credenciales Basic almacenadas por el navegador.
 */
final class RequiredRequestHeaderFilter extends OncePerRequestFilter {
    static final String HEADER = "X-Attendance-Request";
    static final String VALUE = "1";
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!SAFE_METHODS.contains(request.getMethod()) && !VALUE.equals(request.getHeader(HEADER))) {
            SecurityProblems.requestHeaderRequired(response);
            return;
        }
        filterChain.doFilter(request, response);
    }
}
