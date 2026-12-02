package webattendance.calculation.domain;

import java.time.Duration;

/** Limita el descuento a la permanencia y a 45 minutos acumulados por laborador y fecha. */
public final class LunchPolicy {

    private static final Duration DAILY_LIMIT = Duration.ofMinutes(45);

    public Duration deduct(Duration presence, Duration alreadyDeducted) {
        if (presence.isNegative() || alreadyDeducted.isNegative() || alreadyDeducted.compareTo(DAILY_LIMIT) > 0) {
            throw new IllegalArgumentException("La duración de refrigerio acumulada es inválida.");
        }
        Duration remaining = DAILY_LIMIT.minus(alreadyDeducted);
        return presence.compareTo(remaining) < 0 ? presence : remaining;
    }
}
