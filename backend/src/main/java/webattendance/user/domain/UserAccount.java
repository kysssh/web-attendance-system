package webattendance.user.domain;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** Cuenta de acceso. Los datos de la ficha laboral y las credenciales tienen su propio modelo. */
public record UserAccount(UUID id, String username, UserRole role, boolean active, UUID workerId, Instant createdAt) {
    public static final int MAX_USERNAME_LENGTH = 64;
    private static final Pattern USERNAME = Pattern.compile("^[a-z0-9][a-z0-9._-]{2,63}$", Pattern.CASE_INSENSITIVE);

    public UserAccount {
        Objects.requireNonNull(id);
        Objects.requireNonNull(role);
        Objects.requireNonNull(createdAt);
        username = normalizeUsername(username);
        if (role == UserRole.WORKER && workerId == null) {
            throw new IllegalArgumentException("Una cuenta WORKER requiere una ficha de laborador vinculada.");
        }
    }

    public static String normalizeUsername(String input) {
        if (input != null) {
            String username = input.strip();
            if (USERNAME.matcher(username).matches()) {
                return username.toLowerCase(Locale.ROOT);
            }
        }
        throw new IllegalArgumentException("El usuario debe tener entre 3 y 64 letras ASCII, números, puntos, guiones o guiones bajos y empezar con letra o número.");
    }

    public UserAccount withActive(boolean enabled) {
        return new UserAccount(id, username, role, enabled, workerId, createdAt);
    }

    public UserAccount withWorkerId(UUID linkedWorkerId) {
        return new UserAccount(id, username, role, active, linkedWorkerId, createdAt);
    }
}
