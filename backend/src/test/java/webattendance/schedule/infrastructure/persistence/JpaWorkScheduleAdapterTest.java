package webattendance.schedule.infrastructure.persistence;

import java.time.LocalTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import webattendance.schedule.domain.WorkSchedule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JpaWorkScheduleAdapterTest {

    private static final short SCHEDULE_ID = 1;
    private static final WorkSchedule SCHEDULE = new WorkSchedule(LocalTime.of(8, 0), LocalTime.of(17, 0));

    @Mock
    private WorkScheduleJpaRepository repository;

    @ParameterizedTest
    @CsvSource({"1,true", "0,false"})
    void translatesTheConditionalInsertCount(int rows, boolean created) {
        when(repository.insertIfAbsent(SCHEDULE_ID, SCHEDULE.startTime(), SCHEDULE.endTime())).thenReturn(rows);

        assertEquals(created, new JpaWorkScheduleAdapter(repository).createIfAbsent(SCHEDULE));
    }

    @ParameterizedTest
    @CsvSource({"1,true", "0,false"})
    void translatesTheConditionalUpdateCount(int rows, boolean updated) {
        when(repository.updateIfPresent(SCHEDULE_ID, SCHEDULE.startTime(), SCHEDULE.endTime())).thenReturn(rows);

        assertEquals(updated, new JpaWorkScheduleAdapter(repository).updateIfPresent(SCHEDULE));
    }

    @Test
    void looksForTheFixedRowWhenThereIsNoSchedule() {
        when(repository.findById(SCHEDULE_ID)).thenReturn(Optional.empty());

        assertEquals(Optional.empty(), new JpaWorkScheduleAdapter(repository).findCurrent());
    }
}
