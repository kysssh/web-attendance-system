package webattendance.justification.presentation;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import webattendance.justification.domain.Incident.Kind;
import webattendance.justification.domain.Justification;
import webattendance.justification.domain.Justification.Status;

record JustificationResponse(UUID id, UUID workerId, LocalDate date, Kind kind, String reason,
                             String fileName, String contentType, int documentBytes, LocalDate dueDate,
                             Status status, Instant submittedAt, UUID submittedBy, boolean admitted,
                             Instant admittedAt, UUID admittedBy, Instant decidedAt, UUID decidedBy,
                             String decisionComment) {
    static JustificationResponse from(Justification value) {
        var incident = value.incident();
        return new JustificationResponse(value.id(), incident.workerId(), incident.date(), incident.kind(),
                value.reason(), value.fileName(), value.contentType(), value.documentBytes(), value.dueDate(),
                value.status(), value.submittedAt(), value.submittedBy(), value.admitted(), value.admittedAt(),
                value.admittedBy(), value.decidedAt(), value.decidedBy(), value.decisionComment());
    }
}
