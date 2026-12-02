package webattendance.attendance.infrastructure.persistence;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import webattendance.attendance.domain.Attendance;
import webattendance.attendance.domain.AttendanceRepository;

@Repository
class JpaAttendanceAdapter implements AttendanceRepository {

    private final AttendanceJpaRepository rows;
    private final JdbcTemplate jdbc;

    JpaAttendanceAdapter(AttendanceJpaRepository rows, JdbcTemplate jdbc) {
        this.rows = rows;
        this.jdbc = jdbc;
    }

    @Override
    public void lockWorker(UUID workerId) {
        jdbc.queryForObject("select id from workers where id = ? for update", UUID.class, workerId);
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
    public Optional<Attendance> latestForWorker(UUID workerId) {
        return rows.findFirstByWorkerIdOrderByEntryAtDesc(workerId).map(AttendanceRow::toDomain);
    }

    @Override
    public Duration lunchDeductedForWorker(UUID workerId, LocalDate entryDate) {
        Long seconds = rows.sumLunchDeduction(workerId, entryDate.atStartOfDay(), entryDate.plusDays(1).atStartOfDay());
        return seconds == null ? Duration.ZERO : Duration.ofSeconds(seconds);
    }

    @Override
    public Attendance save(Attendance attendance) {
        return rows.saveAndFlush(new AttendanceRow(attendance)).toDomain();
    }

    @Override
    public List<Attendance> list() {
        return rows.findAllByOrderByEntryAtDescIdAsc().stream().map(AttendanceRow::toDomain).toList();
    }
}
