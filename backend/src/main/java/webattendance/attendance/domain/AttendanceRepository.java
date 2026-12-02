package webattendance.attendance.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceRepository {

    /** Mantiene el bloqueo de escritura del trabajador hasta que termina la transacción. */
    void lockWorker(UUID workerId);

    Optional<UUID> findWorkerId(UUID attendanceId);

    Optional<Attendance> find(UUID id);

    Optional<Attendance> latestForWorker(UUID workerId);

    Duration lunchDeductedForWorker(UUID workerId, LocalDate entryDate);

    Attendance save(Attendance attendance);

    List<Attendance> list();
}
