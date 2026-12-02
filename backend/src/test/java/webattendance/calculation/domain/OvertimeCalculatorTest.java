package webattendance.calculation.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.LocalDateTime;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import webattendance.worker.domain.WorkerType;

class OvertimeCalculatorTest {
    private static final LocalDateTime END = LocalDateTime.of(2026, 4, 15, 17, 0);
    private final OvertimeCalculator calculator = new OvertimeCalculator();

    @ParameterizedTest
    @CsvSource({
            "ADMINISTRATIVE,7199,true,0", "ADMINISTRATIVE,7200,true,7200", "ADMINISTRATIVE,7201,true,7201",
            "ADMINISTRATIVE,7800,false,0", "ADMINISTRATIVE,7800,true,7800",
            "LABORER,10799,true,0", "LABORER,10800,true,10800", "LABORER,10801,true,10801",
            "LABORER,10800,false,0", "LABORER,-3600,true,0",
            "TEACHER,59,true,0", "TEACHER,60,true,60", "TEACHER,61,true,61", "TEACHER,60,false,0"
    })
    void appliesInclusiveThresholdsOnlyWhenRequested(WorkerType type, int additional, boolean requested, int expected) {
        var result = calculator.calculate(type, END, END.plusSeconds(additional), requested);

        assertEquals(Duration.ofSeconds(Math.max(0, additional)), result.potential());
        assertEquals(Duration.ofSeconds(expected), result.recognized());
    }
}
