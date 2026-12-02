package webattendance.security;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static webattendance.user.domain.UserRole.ADMINISTRATOR;
import static webattendance.user.domain.UserRole.HUMAN_RESOURCES;
import static webattendance.user.domain.UserRole.WORKER;

import java.util.List;

import org.springframework.http.HttpMethod;
import webattendance.user.domain.UserRole;

/** Matriz compartida por el filtro de acceso y el contrato OpenAPI. */
final class ApiAccessPolicy {
    private static final List<UserRole> ADMIN = List.of(ADMINISTRATOR);
    private static final List<UserRole> GENERAL_READ = List.of(ADMINISTRATOR, HUMAN_RESOURCES);
    private static final List<UserRole> AUTHENTICATED = List.of(ADMINISTRATOR, WORKER, HUMAN_RESOURCES);

    record Rule(HttpMethod method, String path, List<UserRole> roles) {
        String[] roleNames() {
            return roles.stream().map(UserRole::name).toArray(String[]::new);
        }
    }

    static final List<Rule> RULES = List.of(
            route(GET, "/session", AUTHENTICATED),
            route(GET, "/users", ADMIN),
            route(POST, "/users", ADMIN),
            route(GET, "/users/{id}", ADMIN),
            route(PATCH, "/users/{id}/password", ADMIN),
            route(PATCH, "/users/{id}/status", ADMIN),
            route(PATCH, "/users/{id}/worker", ADMIN),
            route(GET, "/workers", GENERAL_READ),
            route(POST, "/workers", ADMIN),
            route(GET, "/workers/{id}", GENERAL_READ),
            route(PUT, "/workers/{id}", ADMIN),
            route(GET, "/workers/{id}/schedule", GENERAL_READ),
            route(PUT, "/workers/{id}/schedule", ADMIN),
            route(GET, "/workers/{id}/schedule/history", GENERAL_READ),
            route(GET, "/attendance", GENERAL_READ),
            route(GET, "/attendance/{id}", GENERAL_READ),
            route(POST, "/attendance/check-in", ADMIN),
            route(POST, "/attendance/check-out", ADMIN),
            route(PATCH, "/attendance/{id}/marks", ADMIN),
            route(GET, "/reports/daily", GENERAL_READ),
            route(GET, "/reports/daily.csv", GENERAL_READ),
            route(GET, "/me", AUTHENTICATED),
            route(GET, "/me/schedule", AUTHENTICATED),
            route(GET, "/me/attendance", AUTHENTICATED),
            route(GET, "/me/attendance/{id}", AUTHENTICATED),
            route(PATCH, "/me/password", AUTHENTICATED),
            route(GET, "/policies", GENERAL_READ),
            route(GET, "/me/justifications", AUTHENTICATED),
            route(GET, "/me/justifiable", AUTHENTICATED),
            route(POST, "/me/justifications", AUTHENTICATED),
            route(GET, "/justifications", GENERAL_READ),
            route(GET, "/justifications/{id}", AUTHENTICATED),
            route(GET, "/justifications/{id}/document", AUTHENTICATED),
            route(PATCH, "/justifications/{id}/decision", ADMIN),
            route(PATCH, "/justifications/{id}/admit", ADMIN),
            route(GET, "/reports", GENERAL_READ),
            route(GET, "/reports.xlsx", GENERAL_READ),
            route(GET, "/attendance.xlsx", GENERAL_READ)
    );

    private ApiAccessPolicy() {}

    static Rule required(HttpMethod method, String path) {
        return RULES.stream().filter(rule -> rule.method().equals(method) && rule.path().equals(path))
                .findFirst().orElseThrow(() -> new IllegalStateException("Operación sin política de acceso: " + method + " " + path));
    }

    private static Rule route(HttpMethod method, String path, List<UserRole> roles) {
        return new Rule(method, "/api/v1" + path, roles);
    }
}
