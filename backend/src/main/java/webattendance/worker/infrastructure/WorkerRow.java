package webattendance.worker.infrastructure;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import webattendance.worker.domain.Worker;
import webattendance.worker.domain.WorkerType;

@Entity
@Table(name = "workers")
class WorkerRow {
    @Id
    private UUID id;

    @Column(nullable = false, length = Worker.MAX_NAME_LENGTH)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WorkerType type;

    @Column(name = "password_hash", nullable = false, length = 60)
    private String passwordHash;

    protected WorkerRow() {
    }

    WorkerRow(Worker worker, String passwordHash) {
        this.id = worker.id();
        this.name = worker.name();
        this.type = worker.type();
        this.passwordHash = passwordHash;
    }

    Worker toDomain() {
        return new Worker(id, name, type);
    }
}
