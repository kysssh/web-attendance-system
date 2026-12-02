package webattendance.attendance.infrastructure.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface AttendanceJpaRepository extends JpaRepository<AttendanceRow, UUID> {

    @Query("select a.workerId from AttendanceRow a where a.id = :id")
    Optional<UUID> findWorkerId(UUID id);

    Optional<AttendanceRow> findByIdAndWorkerId(UUID id, UUID workerId);

    boolean existsByWorkerIdAndExitAtIsNull(UUID workerId);

    boolean existsByWorkerIdAndEntryAtGreaterThanEqualAndEntryAtLessThan(UUID workerId,
            LocalDateTime dayStart, LocalDateTime nextDay);

    List<AttendanceRow> findByEntryAtGreaterThanEqualAndEntryAtLessThanOrderByEntryAtAscIdAsc(
            LocalDateTime dayStart, LocalDateTime nextDay);

    List<AttendanceRow> findByWorkerIdAndEntryAtGreaterThanEqualAndEntryAtLessThanOrderByEntryAtDescIdAsc(
            UUID workerId, LocalDateTime start, LocalDateTime endExclusive);

    @Query("""
           select count(a) > 0 from AttendanceRow a
           where a.workerId = :workerId and a.id <> :excludedId
             and (a.entryAt = :entry
                  or (a.entryAt < :end and (a.exitAt is null or a.exitAt > :entry)
                      and (a.exitAt is null or a.exitAt > a.entryAt)))
           """)
    boolean overlaps(UUID workerId, UUID excludedId, LocalDateTime entry, LocalDateTime end);

    @Query("""
           select sum(a.lunchDeductionSeconds) from AttendanceRow a
           where a.workerId = :workerId and a.id <> :excludedId and a.entryAt >= :dayStart and a.entryAt < :nextDay
           """)
    Long sumLunchDeduction(UUID workerId, UUID excludedId, LocalDateTime dayStart, LocalDateTime nextDay);
}
