package webattendance.attendance.infrastructure.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface AttendanceJpaRepository extends JpaRepository<AttendanceRow, UUID> {

    @Query("select a.workerId from AttendanceRow a where a.id = :id")
    Optional<UUID> findWorkerId(@Param("id") UUID id);

    Optional<AttendanceRow> findFirstByWorkerIdOrderByEntryAtDesc(UUID workerId);

    List<AttendanceRow> findAllByOrderByEntryAtDescIdAsc();

    @Query("""
           select sum(a.lunchDeductionSeconds) from AttendanceRow a
           where a.workerId = :workerId and a.entryAt >= :dayStart and a.entryAt < :nextDay
           """)
    Long sumLunchDeduction(@Param("workerId") UUID workerId,
                          @Param("dayStart") LocalDateTime dayStart, @Param("nextDay") LocalDateTime nextDay);
}
