package webattendance.schedule.application;

import java.time.LocalTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import webattendance.schedule.domain.WorkSchedule;
import webattendance.schedule.domain.WorkScheduleRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkScheduleServiceTest {

    private static final WorkSchedule SCHEDULE = new WorkSchedule(LocalTime.of(8, 0), LocalTime.of(17, 0));

    @Mock
    private WorkScheduleRepository repository;

    private WorkScheduleService service;

    @BeforeEach
    void setUp() {
        service = new WorkScheduleService(repository);
    }

    @Test
    void createsThroughASingleConditionalWrite() {
        when(repository.createIfAbsent(SCHEDULE)).thenReturn(true);

        assertEquals(SCHEDULE, service.create(SCHEDULE));

        verify(repository).createIfAbsent(SCHEDULE);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void reportsAnExistingScheduleWithoutOverwritingIt() {
        when(repository.createIfAbsent(SCHEDULE)).thenReturn(false);

        assertThrows(WorkScheduleAlreadyExistsException.class, () -> service.create(SCHEDULE));

        verify(repository).createIfAbsent(SCHEDULE);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void returnsTheCurrentSchedule() {
        when(repository.findCurrent()).thenReturn(Optional.of(SCHEDULE));

        assertEquals(Optional.of(SCHEDULE), service.findCurrent());
    }

    @Test
    void representsAnUnconfiguredScheduleAsEmpty() {
        when(repository.findCurrent()).thenReturn(Optional.empty());

        assertEquals(Optional.empty(), service.findCurrent());
    }

    @Test
    void updatesBothTimesThroughASingleConditionalWrite() {
        WorkSchedule replacement = new WorkSchedule(LocalTime.of(9, 0), LocalTime.of(18, 0));
        when(repository.updateIfPresent(replacement)).thenReturn(true);

        assertEquals(replacement, service.update(replacement));

        verify(repository).updateIfPresent(replacement);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void reportsAConfiguringPrerequisiteWithoutCreatingOnUpdate() {
        when(repository.updateIfPresent(SCHEDULE)).thenReturn(false);

        assertThrows(WorkScheduleNotFoundException.class, () -> service.update(SCHEDULE));

        verify(repository).updateIfPresent(SCHEDULE);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void rejectsAnAbsentScheduleBeforeWriting() {
        assertThrows(NullPointerException.class, () -> service.create(null));
        assertThrows(NullPointerException.class, () -> service.update(null));

        verifyNoInteractions(repository);
    }
}
