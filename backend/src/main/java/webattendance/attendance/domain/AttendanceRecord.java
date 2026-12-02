package webattendance.attendance.domain;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Marcas reales de un trabajador en un mismo contexto temporal local. */
public final class AttendanceRecord {

    private final UUID workerId;
    private final LocalDateTime entryAt;
    private final LocalDateTime exitAt;

    /**
     * Representa una asistencia abierta a partir de una marca de entrada.
     *
     * @param workerId identificador del trabajador
     * @param entryAt fecha y hora reales de entrada
     * @throws NullPointerException si falta el identificador o la entrada
     */
    public AttendanceRecord(UUID workerId, LocalDateTime entryAt) {
        this(workerId, entryAt, null);
    }

    private AttendanceRecord(UUID workerId, LocalDateTime entryAt, LocalDateTime exitAt) {
        this.workerId = Objects.requireNonNull(workerId, "El identificador del trabajador es obligatorio.");
        this.entryAt = Objects.requireNonNull(entryAt, "La entrada real es obligatoria.");
        if (exitAt != null && exitAt.isBefore(entryAt)) {
            throw new IllegalArgumentException("La salida real debe ser igual o posterior a la entrada.");
        }
        this.exitAt = exitAt;
    }

    public UUID workerId() {
        return workerId;
    }

    public LocalDateTime entryAt() {
        return entryAt;
    }

    /** @return la salida real o un resultado vacío mientras la asistencia siga abierta */
    public Optional<LocalDateTime> exitAt() {
        return Optional.ofNullable(exitAt);
    }

    public boolean isOpen() {
        return exitAt == null;
    }

    /**
     * Devuelve una nueva asistencia con salida a partir de una abierta. La autorización
     * y validación del actor se aplican en el acceso al caso de uso de marcaciones.
     *
     * @param departure fecha y hora reales de salida en el mismo contexto local que la entrada
     * @return nueva asistencia con salida, conservando el identificador y la entrada
     * @throws NullPointerException si falta la salida
     * @throws IllegalStateException si el registro ya contiene una salida
     * @throws IllegalArgumentException si la salida es anterior a la entrada
     */
    public AttendanceRecord withExit(LocalDateTime departure) {
        Objects.requireNonNull(departure, "La salida real es obligatoria.");
        if (!isOpen()) {
            throw new IllegalStateException("La asistencia ya tiene una salida.");
        }
        return new AttendanceRecord(workerId, entryAt, departure);
    }
}
