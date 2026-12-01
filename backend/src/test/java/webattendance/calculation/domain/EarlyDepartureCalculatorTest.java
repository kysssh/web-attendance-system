package webattendance.calculation.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EarlyDepartureCalculatorTest {

    private static final LocalDate EXAMPLE_DATE = LocalDate.of(2026, 4, 15);
    private static final LocalDateTime FORMAL_DEPARTURE = EXAMPLE_DATE.atTime(17, 0);

    private final EarlyDepartureCalculator calculator = new EarlyDepartureCalculator();

    @ParameterizedTest
    @CsvSource({"16:00,60", "16:45,15", "16:59,1", "17:00,0", "18:00,0", "08:30,510"})
    void returnsTheNonNegativeDifference(String actualTime, long lostMinutes) {
        LocalDateTime actualDeparture = EXAMPLE_DATE.atTime(LocalTime.parse(actualTime));

        assertEquals(Duration.ofMinutes(lostMinutes), calculator.calculate(FORMAL_DEPARTURE, actualDeparture));
    }

    @Test
    void preservesSubMinutePrecisionUntilARoundingRuleIsApproved() {
        LocalDateTime actualDeparture = FORMAL_DEPARTURE.minusSeconds(1).minusNanos(1);

        assertEquals(Duration.ofSeconds(1, 1), calculator.calculate(FORMAL_DEPARTURE, actualDeparture));
    }

    @Test
    void includesTheDateInTheDifference() {
        LocalDateTime formalDeparture = EXAMPLE_DATE.plusDays(1).atTime(0, 15);
        LocalDateTime actualDeparture = EXAMPLE_DATE.atTime(23, 45);

        assertEquals(Duration.ofMinutes(30), calculator.calculate(formalDeparture, actualDeparture));
    }

    @Test
    void rejectsAMissingFormalOrActualDeparture() {
        assertThrows(NullPointerException.class, () -> calculator.calculate(null, FORMAL_DEPARTURE));
        assertThrows(NullPointerException.class, () -> calculator.calculate(FORMAL_DEPARTURE, null));
    }
}
