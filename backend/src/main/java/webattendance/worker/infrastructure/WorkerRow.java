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

    @Column(name = "first_names", length = Worker.MAX_NAME_LENGTH)
    private String firstNames;

    @Column(name = "last_names", length = Worker.MAX_NAME_LENGTH)
    private String lastNames;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WorkerType type;

    @Column(length = 8)
    private String dni;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "legacy_name", length = Worker.MAX_NAME_LENGTH)
    private String legacyName;

    protected WorkerRow() {}

    WorkerRow(Worker worker) {
        id = worker.id();
        firstNames = worker.firstNames();
        lastNames = worker.lastNames();
        type = worker.type();
        dni = worker.dni();
        active = worker.active();
        legacyName = worker.legacyName();
    }

    Worker toDomain() {
        return new Worker(id, firstNames, lastNames, type, dni, active, legacyName);
    }
}
