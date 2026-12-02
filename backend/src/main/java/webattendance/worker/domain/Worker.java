package webattendance.worker.domain;

import java.util.Objects;
import java.util.UUID;

/** Ficha del laborador. Los datos previos a la migración conservan su nombre original. */
public record Worker(UUID id, String firstNames, String lastNames, WorkerType type,
                     String dni, boolean active, String legacyName) {

    public static final int MAX_NAME_LENGTH = 120;
    public static final String DNI_PATTERN = "^[0-9]{8}$";

    public Worker {
        Objects.requireNonNull(id);
        Objects.requireNonNull(type);
        if (legacyName == null || firstNames != null || lastNames != null) {
            firstNames = validateName(firstNames);
            lastNames = validateName(lastNames);
        }
        if (dni != null && !dni.matches(DNI_PATTERN)) {
            throw new IllegalArgumentException("El DNI debe tener ocho dígitos.");
        }
    }

    private static String validateName(String name) {
        if (name == null || name.isBlank() || name.strip().length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Los nombres y apellidos deben contener entre 1 y 120 caracteres.");
        }
        return name.strip();
    }
}
