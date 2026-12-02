package webattendance.justification.domain;

import java.time.LocalDate;
import java.util.UUID;

public record Incident(UUID workerId, LocalDate date, Kind kind) {
    public enum Kind { LATE_ARRIVAL, ABSENCE }
}
