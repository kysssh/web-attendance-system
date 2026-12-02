package webattendance.calculation.domain;

import java.time.Duration;
import java.time.LocalDateTime;

public final class LateArrivalCalculator {

    public Duration calculate(LocalDateTime formalStart, LocalDateTime actualEntry, int toleranceMinutes) {
        Duration delay = Duration.between(formalStart, actualEntry);
        return delay.compareTo(Duration.ofMinutes(toleranceMinutes)) > 0 ? delay : Duration.ZERO;
    }
}
