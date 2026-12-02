package webattendance.schedule.infrastructure.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface WorkScheduleJpaRepository extends JpaRepository<WorkScheduleRow, UUID> {

    Optional<WorkScheduleRow> findFirstByWorkerIdAndSupersededFalseAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
            UUID workerId, LocalDate date);

    Optional<WorkScheduleRow> findByWorkerIdAndEffectiveFromAndSupersededFalse(UUID workerId, LocalDate effectiveFrom);

    List<WorkScheduleRow> findByWorkerIdOrderByEffectiveFromDescSupersededAscIdAsc(UUID workerId);

    @Query(value = """
            select distinct on (worker_id) *
            from work_schedules
            where worker_id in (:workerIds) and effective_from <= :date and not superseded
            order by worker_id, effective_from desc
            """, nativeQuery = true)
    List<WorkScheduleRow> findApplicable(Collection<UUID> workerIds, LocalDate date);

}
