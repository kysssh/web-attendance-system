package webattendance.worker.infrastructure;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import webattendance.worker.application.WorkerCredentialLookup;
import webattendance.worker.application.WorkerRepository;
import webattendance.worker.domain.Worker;

@Repository
@Transactional(readOnly = true)
public class JpaWorkerAdapter implements WorkerRepository, WorkerCredentialLookup {
    private final EntityManager entityManager;
    private final WorkerJpaRepository repository;

    public JpaWorkerAdapter(EntityManager entityManager, WorkerJpaRepository repository) {
        this.entityManager = entityManager;
        this.repository = repository;
    }

    @Override
    @Transactional
    public void create(Worker worker, String passwordHash) {
        entityManager.persist(new WorkerRow(worker, passwordHash));
    }

    @Override
    public Optional<Worker> find(UUID id) {
        return repository.findById(id).map(WorkerRow::toDomain);
    }

    @Override
    public List<Worker> list() {
        return repository.findAllByOrderByNameAscIdAsc().stream().map(WorkerRow::toDomain).toList();
    }

    @Override
    public Optional<String> findPasswordHash(UUID workerId) {
        return repository.findPasswordHash(workerId);
    }
}
