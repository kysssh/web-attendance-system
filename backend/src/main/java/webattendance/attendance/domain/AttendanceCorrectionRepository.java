package webattendance.attendance.domain;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AttendanceCorrectionRepository {
    void insert(AttendanceCorrection correction);

    List<AttendanceCorrection> findFor(Collection<UUID> attendanceIds);
}
