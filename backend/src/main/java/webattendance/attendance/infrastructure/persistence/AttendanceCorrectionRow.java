package webattendance.attendance.infrastructure.persistence;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import webattendance.attendance.domain.AttendanceCorrection;
import webattendance.attendance.domain.MarkField;

@Entity
@Table(name = "attendance_corrections")
class AttendanceCorrectionRow {

    @Id
    private UUID id;

    @Column(name = "attendance_id", nullable = false)
    private UUID attendanceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private MarkField field;

    @Column(name = "previous_at", nullable = false)
    private LocalDateTime previousAt;

    @Column(name = "new_at", nullable = false)
    private LocalDateTime newAt;

    @Column(nullable = false, length = AttendanceCorrection.MAX_REASON_LENGTH)
    private String reason;

    @Column(name = "corrected_at", nullable = false)
    private Instant correctedAt;

    @Column(name = "corrected_by", nullable = false, length = 120)
    private String correctedBy;

    @Column(name = "corrected_by_user_id")
    private UUID correctedByUserId;

    protected AttendanceCorrectionRow() {}

    AttendanceCorrectionRow(AttendanceCorrection correction) {
        id = correction.id();
        attendanceId = correction.attendanceId();
        field = correction.field();
        previousAt = correction.previousAt();
        newAt = correction.newAt();
        reason = correction.reason();
        correctedAt = correction.correctedAt();
        correctedBy = correction.correctedBy();
        correctedByUserId = correction.correctedByUserId();
    }

    AttendanceCorrection toDomain() {
        return new AttendanceCorrection(id, attendanceId, field, previousAt, newAt, reason, correctedAt, correctedBy,
                correctedByUserId);
    }
}
