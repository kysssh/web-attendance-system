package webattendance.user.application;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.regex.Pattern;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
class AccountPasswords {
    static final int MIN_CHARACTERS = 12;
    static final int MAX_BYTES = 72;
    static final String INVALID_CURRENT = "La contraseña actual es incorrecta.";
    private static final Pattern BCRYPT = Pattern.compile("\\$2[aby]\\$(0[4-9]|[12][0-9]|3[01])\\$[./A-Za-z0-9]{53}");
    private final PasswordEncoder encoder;

    AccountPasswords(PasswordEncoder encoder) {
        this.encoder = encoder;
    }

    String encode(String password) {
        if (password == null || password.codePointCount(0, password.length()) < MIN_CHARACTERS
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES
                || password.codePoints().anyMatch(Character::isISOControl)
                || password.codePoints().noneMatch(Character::isLetter)
                || password.codePoints().noneMatch(c -> !Character.isLetter(c) && !Character.isWhitespace(c))) {
            throw new IllegalArgumentException("La contraseña requiere al menos 12 caracteres, letras y algún dígito o símbolo, sin caracteres de control y con un máximo de 72 bytes UTF-8.");
        }
        return encoder.encode(password);
    }

    String encodeReplacement(String currentPassword, String newPassword, String currentHash) {
        if (!encoder.matches(currentPassword, currentHash)) {
            throw new IllegalArgumentException(INVALID_CURRENT);
        }
        if (Objects.equals(currentPassword, newPassword)) {
            throw new IllegalArgumentException("La contraseña nueva debe ser distinta de la actual.");
        }
        return encode(newPassword);
    }

    String bootstrapHash(String rawPassword, String hash) {
        if (!hash.isBlank()) {
            if (!BCRYPT.matcher(hash).matches()) {
                throw new IllegalStateException("ATTENDANCE_ADMIN_PASSWORD_HASH debe contener un hash BCrypt válido.");
            }
            return hash;
        }
        if (rawPassword.isBlank()) {
            throw new IllegalStateException("Configura ATTENDANCE_ADMIN_PASSWORD_HASH o ATTENDANCE_ADMIN_PASSWORD para crear la primera cuenta administrativa.");
        }
        try {
            return encode(rawPassword);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(exception.getMessage(), exception);
        }
    }
}
