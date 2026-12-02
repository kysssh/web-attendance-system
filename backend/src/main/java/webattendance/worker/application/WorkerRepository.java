package webattendance.worker.application;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import webattendance.worker.domain.Worker;

public interface WorkerRepository {
    void create(Worker worker);

    void update(Worker worker);

    /** Obtiene la ficha actual bajo un bloqueo que dura hasta el fin de la transacción. */
    Optional<Worker> lock(UUID id);

    Optional<Worker> find(UUID id);

    List<Worker> list();

    List<Worker> findAll(Collection<UUID> ids);

    List<Worker> listActiveOn(LocalDate date);

    void recordActivity(UUID id, LocalDate effectiveFrom, boolean active);
}
