package webattendance.attendance.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceRepository {

    Optional<UUID> findWorkerId(UUID attendanceId);

    Optional<Attendance> find(UUID id);

    Optional<Attendance> findForWorker(UUID id, UUID workerId);

    boolean hasOpen(UUID workerId);

    boolean hasEntryOn(UUID workerId, LocalDate date);

    boolean overlaps(UUID workerId, UUID excludedId, LocalDateTime entry, LocalDateTime end);

    Duration lunchDeductedForWorker(UUID workerId, LocalDate entryDate, UUID excludedId);

    Attendance save(Attendance attendance);

    List<Attendance> listBetween(LocalDate from, LocalDate through);

    List<Attendance> listForWorker(UUID workerId, LocalDate from, LocalDate through);
}
