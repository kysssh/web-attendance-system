package webattendance.calculation.domain;

import java.time.Duration;

/** Aplica un descuento diario acumulado, con una política provisional para las jornadas parciales. */
public final class LunchPolicy {

    private static final Duration DAILY_LIMIT = Duration.ofMinutes(45);

    public enum Status { APPLIED, PROVISIONAL_PARTIAL, PROVISIONAL_REMAINDER, ALREADY_APPLIED }

    public Duration deduct(Duration presence, Duration alreadyDeducted) {
        if (presence.isNegative() || alreadyDeducted.isNegative() || alreadyDeducted.compareTo(DAILY_LIMIT) > 0) {
            throw new IllegalArgumentException("La duración de refrigerio acumulada es inválida.");
        }
        Duration remaining = DAILY_LIMIT.minus(alreadyDeducted);
        return presence.compareTo(remaining) < 0 ? presence : remaining;
    }

    public Status status(boolean completeShift, Duration deducted) {
        if (!completeShift) {
            return Status.PROVISIONAL_PARTIAL;
        }
        if (deducted.isZero()) {
            return Status.ALREADY_APPLIED;
        }
        return deducted.equals(DAILY_LIMIT) ? Status.APPLIED : Status.PROVISIONAL_REMAINDER;
    }
}
