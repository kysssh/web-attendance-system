package webattendance.worker.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import webattendance.worker.domain.Worker;

/** Persistencia de trabajadores y aprovisionamiento atómico de su credencial inicial. */
public interface WorkerRepository {
    void create(Worker worker, String passwordHash);

    Optional<Worker> find(UUID id);

    List<Worker> list();
}
