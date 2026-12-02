package webattendance.attendance.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Repository;
import webattendance.attendance.domain.AttendanceCorrection;
import webattendance.attendance.domain.AttendanceCorrectionRepository;

@Repository
class JpaAttendanceCorrectionAdapter implements AttendanceCorrectionRepository {
    private final AttendanceCorrectionJpaRepository rows;

    JpaAttendanceCorrectionAdapter(AttendanceCorrectionJpaRepository rows) {
        this.rows = rows;
    }

    @Override
    public void insert(AttendanceCorrection correction) {
        rows.saveAndFlush(new AttendanceCorrectionRow(correction));
    }

    @Override
    public List<AttendanceCorrection> findFor(Collection<UUID> attendanceIds) {
        if (attendanceIds.isEmpty()) {
            return List.of();
        }
        return rows.findByAttendanceIdInOrderByCorrectedAtAscIdAsc(attendanceIds).stream()
                .map(AttendanceCorrectionRow::toDomain).toList();
    }
}
