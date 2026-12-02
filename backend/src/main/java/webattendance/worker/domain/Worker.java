package webattendance.worker.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Datos mínimos de un trabajador en el dominio.
 *
 * @param id identificador técnico provisional, independiente del documento de identidad
 * @param name nombre visible del trabajador
 * @param type categoría laboral
 */
public record Worker(UUID id, String name, WorkerType type) {

    public static final int MAX_NAME_LENGTH = 120;

    /**
     * Valida los datos necesarios para representar al trabajador.
     *
     * @throws NullPointerException si falta el identificador, el nombre o la categoría
     * @throws IllegalArgumentException si el nombre está en blanco
     */
    public Worker {
        Objects.requireNonNull(id, "El identificador del trabajador es obligatorio.");
        Objects.requireNonNull(name, "El nombre del trabajador es obligatorio.");
        Objects.requireNonNull(type, "La categoría laboral es obligatoria.");
        if (name.isBlank()) {
            throw new IllegalArgumentException("El nombre del trabajador debe contener texto.");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("El nombre del trabajador supera los 120 caracteres.");
        }
    }
}
