package webattendance.justification.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record Justification(UUID id, Incident incident, String reason, String fileName, String contentType,
                            int documentBytes, LocalDate dueDate, Status status, UUID submittedBy,
                            Instant submittedAt, UUID admittedBy, Instant admittedAt, UUID decidedBy,
                            Instant decidedAt, String decisionComment) {
    public enum Status { PENDING, LATE, APPROVED, REJECTED }
    public enum Decision { APPROVE, REJECT }

    public boolean admitted() {
        return admittedAt != null;
    }
}
