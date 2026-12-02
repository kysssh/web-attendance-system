package webattendance.schedule.domain;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public record WorkScheduleVersion(UUID id, UUID workerId, WorkSchedule schedule, LocalDate effectiveFrom,
                                  boolean superseded) {

    public WorkScheduleVersion {
        Objects.requireNonNull(id);
        Objects.requireNonNull(workerId);
        Objects.requireNonNull(schedule);
        Objects.requireNonNull(effectiveFrom);
    }
}
