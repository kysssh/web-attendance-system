package webattendance.attendance.domain;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

public record AttendanceCorrection(UUID id, UUID attendanceId, MarkField field, LocalDateTime previousAt,
                                   LocalDateTime newAt, String reason, Instant correctedAt, String correctedBy,
                                   UUID correctedByUserId) {

    public static final int MAX_REASON_LENGTH = 500;

    public AttendanceCorrection {
        Objects.requireNonNull(id);
        Objects.requireNonNull(attendanceId);
        Objects.requireNonNull(field);
        Objects.requireNonNull(previousAt);
        Objects.requireNonNull(newAt);
        Objects.requireNonNull(correctedAt);
        Objects.requireNonNull(correctedBy);
        if (previousAt.equals(newAt)) {
            throw new IllegalArgumentException("La corrección debe cambiar la hora registrada.");
        }
        if (reason == null || reason.isBlank() || reason.strip().length() > MAX_REASON_LENGTH) {
            throw new IllegalArgumentException("El motivo debe contener entre 1 y 500 caracteres.");
        }
        reason = reason.strip();
    }
}
