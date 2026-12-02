package webattendance.user.presentation;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import webattendance.user.application.UserService;
import webattendance.user.domain.UserAccount;
import webattendance.user.domain.UserRole;

@RestController
@RequestMapping(value = "/api/v1/users", produces = MediaType.APPLICATION_JSON_VALUE)
class UserController {
    private final UserService users;

    UserController(UserService users) {
        this.users = users;
    }

    @PostMapping
    @Operation(summary = "Crear una cuenta con rol y vínculo laboral opcional según el rol")
    @ApiResponse(responseCode = "201", description = "Cuenta creada",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = UserResponse.class)),
            headers = @Header(name = HttpHeaders.LOCATION, schema = @Schema(type = "string")))
    ResponseEntity<UserResponse> create(@Valid @RequestBody UserRequest request) {
        var account = users.create(request.username(), request.password(), request.role(), request.workerId());
        return ResponseEntity.created(URI.create("/api/v1/users/" + account.id())).body(UserResponse.from(account));
    }

    @GetMapping
    @Operation(summary = "Listar cuentas activas e inactivas")
    List<UserResponse> list() {
        return users.list().stream().map(UserResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar una cuenta por UUID")
    UserResponse find(@PathVariable UUID id) {
        return UserResponse.from(users.find(id));
    }

    @PatchMapping("/{id}/password")
    @Operation(summary = "Cambiar la contraseña de una cuenta")
    UserResponse password(@PathVariable UUID id, @Valid @RequestBody PasswordRequest request) {
        return UserResponse.from(users.resetPassword(id, request.password()));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Activar o desactivar una cuenta conservando al menos un administrador activo")
    UserResponse status(@PathVariable UUID id, @Valid @RequestBody StatusRequest request) {
        return UserResponse.from(users.setStatus(id, request.active()));
    }

    @PatchMapping("/{id}/worker")
    @Operation(summary = "Vincular una ficha a una cuenta existente",
            description = "Envía workerId con el UUID de una ficha libre o null para desvincular una cuenta administrativa o de RRHH.")
    UserResponse linkWorker(@PathVariable UUID id, @RequestBody WorkerLinkRequest request) {
        return UserResponse.from(users.linkWorker(id, request.workerId()));
    }

    record UserRequest(@NotBlank @Size(max = UserAccount.MAX_USERNAME_LENGTH) String username,
                       @NotBlank @Size(min = 12, max = 72) @Schema(format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
                       String password, @NotNull UserRole role,
                       @Schema(description = "Obligatorio para WORKER. Un mismo laborador puede vincularse a una sola cuenta.")
                       UUID workerId) {
        @Override
        public String toString() {
            return "UserRequest[username=" + username + ", role=" + role + ", workerId=" + workerId + "]";
        }
    }

    record PasswordRequest(
            @NotBlank @Size(min = 12, max = 72) @Schema(format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
            String password) {
        @Override
        public String toString() {
            return "PasswordRequest[redacted]";
        }
    }

    record StatusRequest(@NotNull Boolean active) {}

    record WorkerLinkRequest(@JsonProperty(value = "workerId", required = true)
                             @Schema(types = {"string", "null"}, format = "uuid", requiredMode = Schema.RequiredMode.REQUIRED)
                             UUID workerId) {}

    record UserResponse(UUID id, String username, UserRole role, boolean active, UUID workerId, Instant createdAt) {
        static UserResponse from(UserAccount account) {
            return new UserResponse(account.id(), account.username(), account.role(), account.active(),
                    account.workerId(), account.createdAt());
        }
    }
}
