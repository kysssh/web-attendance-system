package webattendance.schedule.application;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import webattendance.schedule.domain.WorkSchedule;
import webattendance.schedule.domain.WorkScheduleRepository;
import webattendance.schedule.domain.WorkScheduleVersion;
import webattendance.worker.application.WorkerService;

@Service
@Transactional(readOnly = true)
public class WorkScheduleService {

    private final WorkScheduleRepository repository;
    private final WorkerService workers;
    private final Clock clock;

    public WorkScheduleService(WorkScheduleRepository repository, WorkerService workers, Clock clock) {
        this.repository = repository;
        this.workers = workers;
        this.clock = clock;
    }

    @Transactional
    public WorkScheduleVersion assign(UUID workerId, WorkSchedule schedule, LocalDate effectiveFrom) {
        workers.lock(workerId);
        var existing = repository.findStartingOn(workerId, effectiveFrom);
        if (existing.filter(version -> version.schedule().equals(schedule)).isPresent()) {
            return existing.orElseThrow();
        }
        if (effectiveFrom.isBefore(LocalDate.now(clock))) {
            throw new ScheduleConflictException("La vigencia de un cambio debe comenzar hoy o en una fecha futura.");
        }
        existing.ifPresent(version -> repository.supersede(version.id()));
        var assigned = new WorkScheduleVersion(UUID.randomUUID(), workerId, schedule, effectiveFrom, false);
        repository.insert(assigned);
        return assigned;
    }

    public WorkScheduleVersion current(UUID workerId) {
        workers.find(workerId);
        return applicable(workerId, LocalDate.now(clock)).orElseThrow(WorkScheduleNotFoundException::new);
    }

    public List<WorkScheduleVersion> history(UUID workerId) {
        workers.find(workerId);
        return repository.history(workerId);
    }

    public Optional<WorkScheduleVersion> applicable(UUID workerId, LocalDate date) {
        return repository.findApplicable(workerId, date);
    }

    public List<WorkScheduleVersion> applicable(Collection<UUID> workerIds, LocalDate date) {
        return workerIds.isEmpty() ? List.of() : repository.findApplicable(workerIds, date);
    }
}
