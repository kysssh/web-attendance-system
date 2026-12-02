package webattendance.presentation;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;

/** Formato de hora local del contrato HTTP y CSV. */
public final class HttpTimes {
    public static final String MINUTE_PATTERN = "^(?:[01][0-9]|2[0-3]):[0-5][0-9]$";

    private HttpTimes() {}

    public static LocalTime parseOptional(String time) {
        return time == null ? null : LocalTime.parse(time);
    }

    public static String format(LocalDateTime time) {
        return time == null ? null : time.toLocalTime().truncatedTo(ChronoUnit.MINUTES).toString();
    }
}
