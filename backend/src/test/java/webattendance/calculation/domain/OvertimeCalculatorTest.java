package webattendance.calculation.domain;

import java.time.Duration;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import webattendance.calculation.domain.OvertimeCalculator.AppliedPolicy;
import webattendance.calculation.domain.OvertimeCalculator.Recognition;
import webattendance.calculation.domain.OvertimeCalculator.Status;
import webattendance.worker.domain.WorkerType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class OvertimeCalculatorTest {

    private static final LocalDateTime FORMAL_EXIT = LocalDateTime.of(2026, 4, 15, 17, 0);

    @ParameterizedTest
    @CsvSource({
            "ADMINISTRATIVE,7199,false,0", "ADMINISTRATIVE,7200,true,0", "ADMINISTRATIVE,7201,true,1",
            "LABORER,10799,false,0", "LABORER,10800,true,0", "LABORER,10801,true,1"
    })
    void appliesInclusiveThresholdsInBothProvisionalModes(
            WorkerType type, long additionalSeconds, boolean meetsThreshold, long excessSeconds) {
        LocalDateTime actual = FORMAL_EXIT.plusSeconds(additionalSeconds);
        var full = new OvertimeCalculator(Recognition.FULL).calculate(type, FORMAL_EXIT, actual);
        var excess = new OvertimeCalculator(Recognition.EXCESS).calculate(type, FORMAL_EXIT, actual);

        assertEquals(Duration.ofSeconds(additionalSeconds), full.potential());
        assertEquals(Duration.ofSeconds(meetsThreshold ? additionalSeconds : 0), full.recognized());
        assertEquals(Duration.ofSeconds(excessSeconds), excess.recognized());
        assertEquals(meetsThreshold ? Status.PROVISIONAL : Status.BELOW_THRESHOLD, full.status());
        assertEquals(full.status(), excess.status());
        assertEquals(AppliedPolicy.FULL, full.policy());
        assertEquals(AppliedPolicy.EXCESS, excess.policy());
    }

    @Test
    void distinguishesAnUnapprovedRecognitionFromBelowThresholdZero() {
        var calculator = new OvertimeCalculator(Recognition.PENDING);
        var ineligible = calculator.calculate(WorkerType.ADMINISTRATIVE, FORMAL_EXIT, FORMAL_EXIT.plusSeconds(7199));
        var eligible = calculator.calculate(WorkerType.ADMINISTRATIVE, FORMAL_EXIT, FORMAL_EXIT.plusHours(2));

        assertEquals(Duration.ZERO, ineligible.recognized());
        assertEquals(Status.BELOW_THRESHOLD, ineligible.status());
        assertNull(eligible.recognized());
        assertEquals(Status.PENDING_APPROVAL, eligible.status());
    }

    @Test
    void retainsTheTeachingFractionAsAProvisionalInterpretationOfTheActa() {
        var calculator = new OvertimeCalculator(Recognition.PENDING);
        var result = calculator.calculate(WorkerType.TEACHER, FORMAL_EXIT, FORMAL_EXIT.plusNanos(1));

        assertEquals(Duration.ofNanos(1), result.potential());
        assertEquals(result.potential(), result.recognized());
        assertEquals(AppliedPolicy.ACTA, result.policy());
        assertEquals(Status.PROVISIONAL, result.status());
    }

    @Test
    void neverTreatsEarlyDepartureAsOvertime() {
        var result = new OvertimeCalculator(Recognition.FULL)
                .calculate(WorkerType.LABORER, FORMAL_EXIT, FORMAL_EXIT.minusHours(1));

        assertEquals(Duration.ZERO, result.potential());
        assertEquals(Duration.ZERO, result.recognized());
    }
}
