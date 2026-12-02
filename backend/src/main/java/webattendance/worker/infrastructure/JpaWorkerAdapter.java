package webattendance.worker.infrastructure;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import webattendance.worker.application.WorkerRepository;
import webattendance.worker.domain.Worker;

@Repository
class JpaWorkerAdapter implements WorkerRepository {
    private final EntityManager entityManager;
    private final WorkerJpaRepository rows;
    private final JdbcTemplate jdbc;

    JpaWorkerAdapter(EntityManager entityManager, WorkerJpaRepository rows, JdbcTemplate jdbc) {
        this.entityManager = entityManager;
        this.rows = rows;
        this.jdbc = jdbc;
    }

    @Override
    public void create(Worker worker) {
        entityManager.persist(new WorkerRow(worker));
        entityManager.flush();
    }

    @Override
    public void update(Worker worker) {
        entityManager.merge(new WorkerRow(worker));
        entityManager.flush();
    }

    @Override
    public Optional<Worker> lock(UUID id) {
        return rows.lock(id).map(WorkerRow::toDomain);
    }

    @Override
    public Optional<Worker> find(UUID id) {
        return rows.findById(id).map(WorkerRow::toDomain);
    }

    @Override
    public List<Worker> list() {
        return rows.list().stream().map(WorkerRow::toDomain).toList();
    }

    @Override
    public List<Worker> findAll(Collection<UUID> ids) {
        return rows.findAllById(ids).stream().map(WorkerRow::toDomain).toList();
    }

    @Override
    public List<Worker> listActiveOn(LocalDate date) {
        return rows.listActiveOn(date).stream().map(WorkerRow::toDomain).toList();
    }

    @Override
    public void recordActivity(UUID id, LocalDate effectiveFrom, boolean active) {
        jdbc.update("""
                insert into worker_activity (worker_id, effective_from, active) values (?, ?, ?)
                on conflict (worker_id, effective_from) do update set active = excluded.active
                """, id, effectiveFrom, active);
    }
}
