package webattendance.schedule.domain;

import java.time.LocalTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WorkScheduleTest {

    @ParameterizedTest
    @CsvSource({"08:00,17:00", "00:00,23:59"})
    void acceptsMinutePrecisionSchedulesOfTheSameDay(String start, String end) {
        LocalTime startTime = LocalTime.parse(start);
        LocalTime endTime = LocalTime.parse(end);

        WorkSchedule schedule = new WorkSchedule(startTime, endTime);

        assertEquals(startTime, schedule.startTime());
        assertEquals(endTime, schedule.endTime());
    }

    @ParameterizedTest
    @CsvSource({
            "08:00,08:00",
            "22:00,06:00",
            "08:00:01,17:00",
            "08:00,17:00:01",
            "08:00,17:00:00.001"
    })
    void rejectsTimesOutsideTheCurrentModel(String start, String end) {
        LocalTime startTime = LocalTime.parse(start);
        LocalTime endTime = LocalTime.parse(end);

        assertThrows(IllegalArgumentException.class, () -> new WorkSchedule(startTime, endTime));
    }

    @Test
    void rejectsMissingTimes() {
        assertThrows(NullPointerException.class, () -> new WorkSchedule(null, LocalTime.of(17, 0)));
        assertThrows(NullPointerException.class, () -> new WorkSchedule(LocalTime.of(8, 0), null));
    }
}
