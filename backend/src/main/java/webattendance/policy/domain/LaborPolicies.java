package webattendance.policy.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Map;

import webattendance.worker.domain.WorkerType;

public final class LaborPolicies {
    public static final int LUNCH_MINUTES = 45;
    public static final int JUSTIFICATION_DEADLINE_BUSINESS_DAYS = 3;
    public static final int MAX_DOCUMENT_MB = 5;
    public static final int MAX_DOCUMENT_BYTES = MAX_DOCUMENT_MB * 1024 * 1024;
    public static final Map<WorkerType, Integer> OVERTIME_THRESHOLD_MINUTES = Map.of(
            WorkerType.ADMINISTRATIVE, 120, WorkerType.TEACHER, 1, WorkerType.LABORER, 180);

    private LaborPolicies() {}

    public static boolean isWorkday(LocalDate date) {
        return date.getDayOfWeek().compareTo(DayOfWeek.FRIDAY) <= 0;
    }

    public static LocalDate justificationDeadline(LocalDate date) {
        int remaining = JUSTIFICATION_DEADLINE_BUSINESS_DAYS;
        while (remaining > 0) {
            date = date.plusDays(1);
            if (isWorkday(date)) {
                remaining--;
            }
        }
        return date;
    }
}
