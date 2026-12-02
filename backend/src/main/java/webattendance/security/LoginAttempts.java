package webattendance.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import webattendance.user.domain.UserAccount;

/** Presupuesto de intentos para HTTP Basic en una instancia del backend. */
final class LoginAttempts {
    private static final int MAX_FAILURES = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    private record Failures(int count, Instant expiresAt) {}

    private final Clock clock;
    private final int capacityPerBucket;
    private final List<Map<String, Failures>> buckets;

    LoginAttempts(Clock clock) {
        this(clock, 64, 64);
    }

    LoginAttempts(Clock clock, int bucketCount, int capacityPerBucket) {
        this.clock = clock;
        this.capacityPerBucket = capacityPerBucket;
        this.buckets = IntStream.range(0, bucketCount)
                .<Map<String, Failures>>mapToObj(ignored -> new HashMap<>()).toList();
    }

    Authentication authenticate(String username, Supplier<Authentication> verify) {
        var key = attemptKey(username);
        var bucket = buckets.get(Math.floorMod(key.hashCode(), buckets.size()));
        // Incluye la verificación BCrypt para que dos solicitudes del mismo usuario no adelanten el contador.
        synchronized (bucket) {
            var now = clock.instant();
            bucket.values().removeIf(entry -> !entry.expiresAt().isAfter(now));
            var previous = bucket.get(key);
            if (previous != null && previous.count() >= MAX_FAILURES) {
                throw blocked(now, previous.expiresAt());
            }
            if (previous == null && bucket.size() >= capacityPerBucket) {
                var nextSlot = bucket.values().stream().map(Failures::expiresAt).min(Instant::compareTo).orElseThrow();
                throw blocked(now, nextSlot);
            }
            try {
                var result = verify.get();
                bucket.remove(key);
                return result;
            } catch (BadCredentialsException | AccountStatusException rejected) {
                int count = previous == null ? 1 : previous.count() + 1;
                bucket.put(key, new Failures(count, clock.instant().plus(WINDOW)));
                throw rejected;
            }
        }
    }

    private static String attemptKey(String username) {
        try {
            return UserAccount.normalizeUsername(username);
        } catch (IllegalArgumentException ignored) {
            return "";
        }
    }

    private static LoginThrottledException blocked(Instant now, Instant until) {
        var remaining = Duration.between(now, until);
        long seconds = remaining.toSeconds() + (remaining.getNano() == 0 ? 0 : 1);
        return new LoginThrottledException(seconds);
    }
}
