package webattendance.attendance.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

interface AttendanceCorrectionJpaRepository extends JpaRepository<AttendanceCorrectionRow, UUID> {
    List<AttendanceCorrectionRow> findByAttendanceIdInOrderByCorrectedAtAscIdAsc(Collection<UUID> attendanceIds);
}
