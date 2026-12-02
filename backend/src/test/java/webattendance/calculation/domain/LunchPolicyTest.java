package webattendance.calculation.domain;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LunchPolicyTest {

    private final LunchPolicy policy = new LunchPolicy();

    @ParameterizedTest
    @CsvSource({"540,0,45", "15,0,15", "480,15,30", "120,45,0", "0,0,0"})
    void capsEachDeductionByPresenceAndRemainingDailyAmount(int presence, int used, int expected) {
        assertEquals(Duration.ofMinutes(expected), policy.deduct(Duration.ofMinutes(presence), Duration.ofMinutes(used)));
    }

    @Test
    void rejectsInvalidDurations() {
        assertThrows(IllegalArgumentException.class, () -> policy.deduct(Duration.ofSeconds(-1), Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> policy.deduct(Duration.ZERO, Duration.ofSeconds(2701)));
    }
}
