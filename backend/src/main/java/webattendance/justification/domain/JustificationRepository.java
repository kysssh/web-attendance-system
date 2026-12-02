package webattendance.justification.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import webattendance.justification.domain.Justification.Status;

public interface JustificationRepository {
    Optional<Justification> find(UUID id);
    Optional<Justification> lock(UUID id);
    List<Justification> list(Status status, LocalDate from, LocalDate to, UUID workerId);
    Set<Incident> approvedBetween(LocalDate from, LocalDate to, UUID workerId);
    byte[] document(UUID id);
    void insert(Justification justification, byte[] bytes);
    void admit(UUID id, UUID actor, Instant at);
    void decide(UUID id, Status status, UUID actor, Instant at, String comment);
}
