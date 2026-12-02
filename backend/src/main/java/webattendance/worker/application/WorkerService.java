package webattendance.worker.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import webattendance.worker.domain.Worker;
import webattendance.worker.domain.WorkerType;

@Service
@Transactional(readOnly = true)
public class WorkerService {
    private final WorkerRepository repository;
    private final Clock clock;

    public WorkerService(WorkerRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public Worker register(String firstNames, String lastNames, WorkerType type, String dni, Boolean active) {
        var worker = new Worker(UUID.randomUUID(), firstNames, lastNames, type, dni, active == null || active, null);
        repository.create(worker);
        repository.recordActivity(worker.id(), LocalDate.now(clock), worker.active());
        return worker;
    }

    @Transactional
    public Worker update(UUID id, String firstNames, String lastNames, WorkerType type, String dni, Boolean active) {
        var stored = lock(id);
        var worker = new Worker(id, firstNames, lastNames, type, dni, active == null ? stored.active() : active,
                stored.legacyName());
        repository.update(worker);
        if (worker.active() != stored.active()) {
            repository.recordActivity(id, LocalDate.now(clock), worker.active());
        }
        return worker;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Worker lock(UUID id) {
        return repository.lock(id).orElseThrow(WorkerNotFoundException::new);
    }

    public Worker find(UUID id) {
        return repository.find(id).orElseThrow(WorkerNotFoundException::new);
    }

    public List<Worker> list() {
        return repository.list();
    }

    public List<Worker> findAll(Collection<UUID> ids) {
        return ids.isEmpty() ? List.of() : repository.findAll(ids);
    }

    public List<Worker> listActiveOn(LocalDate date) {
        return repository.listActiveOn(date);
    }
}
