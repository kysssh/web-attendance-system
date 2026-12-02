package webattendance.attendance.infrastructure.persistence;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Repository;
import webattendance.attendance.domain.Attendance;
import webattendance.attendance.domain.AttendanceRepository;

@Repository
class JpaAttendanceAdapter implements AttendanceRepository {

    private final AttendanceJpaRepository rows;

    JpaAttendanceAdapter(AttendanceJpaRepository rows) {
        this.rows = rows;
    }

    @Override
    public Optional<UUID> findWorkerId(UUID attendanceId) {
        return rows.findWorkerId(attendanceId);
    }

    @Override
    public Optional<Attendance> find(UUID id) {
        return rows.findById(id).map(AttendanceRow::toDomain);
    }

    @Override
    public Optional<Attendance> findForWorker(UUID id, UUID workerId) {
        return rows.findByIdAndWorkerId(id, workerId).map(AttendanceRow::toDomain);
    }

    @Override
    public boolean hasOpen(UUID workerId) {
        return rows.existsByWorkerIdAndExitAtIsNull(workerId);
    }

    @Override
    public boolean hasEntryOn(UUID workerId, LocalDate date) {
        return rows.existsByWorkerIdAndEntryAtGreaterThanEqualAndEntryAtLessThan(workerId,
                date.atStartOfDay(), date.plusDays(1).atStartOfDay());
    }

    @Override
    public boolean overlaps(UUID workerId, UUID excludedId, LocalDateTime entry, LocalDateTime end) {
        return rows.overlaps(workerId, excludedId, entry, end);
    }

    @Override
    public Duration lunchDeductedForWorker(UUID workerId, LocalDate entryDate, UUID excludedId) {
        Long seconds = rows.sumLunchDeduction(workerId, excludedId, entryDate.atStartOfDay(),
                entryDate.plusDays(1).atStartOfDay());
        return seconds == null ? Duration.ZERO : Duration.ofSeconds(seconds);
    }

    @Override
    public Attendance save(Attendance attendance) {
        return rows.saveAndFlush(new AttendanceRow(attendance)).toDomain();
    }

    @Override
    public List<Attendance> listBetween(LocalDate from, LocalDate through) {
        return rows.findByEntryAtGreaterThanEqualAndEntryAtLessThanOrderByEntryAtAscIdAsc(
                from.atStartOfDay(), through.plusDays(1).atStartOfDay()).stream().map(AttendanceRow::toDomain).toList();
    }

    @Override
    public List<Attendance> listForWorker(UUID workerId, LocalDate from, LocalDate through) {
        return rows.findByWorkerIdAndEntryAtGreaterThanEqualAndEntryAtLessThanOrderByEntryAtDescIdAsc(
                workerId, from.atStartOfDay(), through.plusDays(1).atStartOfDay()).stream()
                .map(AttendanceRow::toDomain).toList();
    }
}
