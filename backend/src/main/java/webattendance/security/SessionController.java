package webattendance.security;

import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import webattendance.user.domain.UserRole;

@RestController
class SessionController {
    @GetMapping(value = "/api/v1/session", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Verificar las credenciales y devolver la identidad, el rol y la ficha vinculada")
    SessionResponse session(@Parameter(hidden = true) @AuthenticationPrincipal AuthenticatedUser principal) {
        var account = principal.account();
        return new SessionResponse(account.id(), account.username(), account.role(), account.workerId());
    }

    record SessionResponse(UUID id, String username, UserRole role, UUID workerId) {}
}
