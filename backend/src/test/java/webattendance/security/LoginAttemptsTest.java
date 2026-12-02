package webattendance.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

class LoginAttemptsTest {
    private final MutableClock clock = new MutableClock();
    private final LoginAttempts attempts = new LoginAttempts(clock);

    @Test
    void blocksAfterFiveFailuresAndUnlocksExactlyFifteenMinutesLater() {
        failFive(attempts, "cuenta-qa");
        assertEquals(900, blockSeconds(attempts, " CUENTA-QA "));
        clock.advance(Duration.ofMinutes(15).minusMillis(500));
        assertEquals(1, blockSeconds(attempts, "cuenta-qa"));
        clock.advance(Duration.ofMillis(500));

        assertEquals("cuenta-qa", attempts.authenticate("cuenta-qa", LoginAttemptsTest::success).getName());
        failFive(attempts, "cuenta-qa");
        assertEquals(900, blockSeconds(attempts, "cuenta-qa"));
    }

    @Test
    void successfulAuthenticationClearsPriorFailuresForThatUsername() {
        for (int i = 0; i < 4; i++) {
            assertThrows(BadCredentialsException.class, () -> attempts.authenticate("cuenta-qa", LoginAttemptsTest::reject));
        }
        attempts.authenticate("CUENTA-QA", LoginAttemptsTest::success);

        failFive(attempts, "cuenta-qa");
        assertEquals(900, blockSeconds(attempts, "cuenta-qa"));
        assertEquals("cuenta-qa", attempts.authenticate("otra-cuenta", LoginAttemptsTest::success).getName());
    }

    @Test
    void retainsActiveBlocksAtCapacityAndReusesExpiredEntries() {
        var limited = new LoginAttempts(clock, 1, 2);
        failFive(limited, "cuenta-qa");
        assertThrows(BadCredentialsException.class, () -> limited.authenticate("otra-cuenta", LoginAttemptsTest::reject));
        assertEquals(900, blockSeconds(limited, "sin-cupo"));
        assertEquals(900, blockSeconds(limited, "cuenta-qa"));
        clock.advance(Duration.ofMinutes(15));
        assertEquals("cuenta-qa", limited.authenticate("sin-cupo", LoginAttemptsTest::success).getName());
    }

    @Test
    void countsConcurrentFailuresOnceAndStopsFurtherCredentialChecks() throws Exception {
        var start = new CountDownLatch(1);
        var checks = new AtomicInteger();
        List<Future<Boolean>> outcomes = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(8)) {
            for (int i = 0; i < 8; i++) {
                outcomes.add(executor.submit(() -> {
                    start.await();
                    try {
                        attempts.authenticate("cuenta-qa", () -> {
                            checks.incrementAndGet();
                            return reject();
                        });
                        throw new AssertionError("Se aceptaron credenciales inválidas.");
                    } catch (BadCredentialsException rejected) {
                        return false;
                    } catch (LoginThrottledException blocked) {
                        return true;
                    }
                }));
            }
            start.countDown();
            int blocked = 0;
            for (var outcome : outcomes) {
                if (outcome.get(5, TimeUnit.SECONDS)) {
                    blocked++;
                }
            }
            assertEquals(5, checks.get());
            assertEquals(3, blocked);
        }
    }

    private static void failFive(LoginAttempts limiter, String username) {
        for (int i = 0; i < 5; i++) {
            assertThrows(BadCredentialsException.class, () -> limiter.authenticate(username, LoginAttemptsTest::reject));
        }
    }

    private static long blockSeconds(LoginAttempts limiter, String username) {
        return assertThrows(LoginThrottledException.class,
                () -> limiter.authenticate(username, LoginAttemptsTest::success)).retryAfterSeconds();
    }

    private static Authentication success() {
        return UsernamePasswordAuthenticationToken.authenticated("cuenta-qa", null, List.of());
    }

    private static Authentication reject() {
        throw new BadCredentialsException("Credenciales de prueba rechazadas.");
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.EPOCH;

        void advance(Duration elapsed) {
            now = now.plus(elapsed);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(now, zone);
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
