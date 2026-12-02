package webattendance.schedule.infrastructure.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Repository;
import webattendance.schedule.domain.WorkScheduleRepository;
import webattendance.schedule.domain.WorkScheduleVersion;

@Repository
class JpaWorkScheduleAdapter implements WorkScheduleRepository {

    private final WorkScheduleJpaRepository rows;

    JpaWorkScheduleAdapter(WorkScheduleJpaRepository rows) {
        this.rows = rows;
    }

    @Override
    public Optional<WorkScheduleVersion> findApplicable(UUID workerId, LocalDate date) {
        return rows.findFirstByWorkerIdAndSupersededFalseAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                workerId, date).map(WorkScheduleRow::toDomain);
    }

    @Override
    public List<WorkScheduleVersion> findApplicable(Collection<UUID> workerIds, LocalDate date) {
        return rows.findApplicable(workerIds, date).stream().map(WorkScheduleRow::toDomain).toList();
    }

    @Override
    public Optional<WorkScheduleVersion> findStartingOn(UUID workerId, LocalDate date) {
        return rows.findByWorkerIdAndEffectiveFromAndSupersededFalse(workerId, date).map(WorkScheduleRow::toDomain);
    }

    @Override
    public List<WorkScheduleVersion> history(UUID workerId) {
        return rows.findByWorkerIdOrderByEffectiveFromDescSupersededAscIdAsc(workerId).stream()
                .map(WorkScheduleRow::toDomain).toList();
    }

    @Override
    public void insert(WorkScheduleVersion version) {
        rows.saveAndFlush(new WorkScheduleRow(version));
    }

    @Override
    public void supersede(UUID id) {
        rows.findById(id).orElseThrow().supersede();
        rows.flush();
    }
}
