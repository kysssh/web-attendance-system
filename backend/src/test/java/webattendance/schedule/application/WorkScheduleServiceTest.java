package webattendance.schedule.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.schedule.domain.WorkScheduleRepository;
import webattendance.schedule.domain.WorkScheduleVersion;
import webattendance.worker.application.WorkerService;

class WorkScheduleServiceTest {
    private static final UUID WORKER = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);
    private static final ZoneId ZONE = ZoneId.of("America/Lima");
    private static final WorkSchedule SHIFT = new WorkSchedule(LocalTime.of(8, 0), LocalTime.of(17, 0), 5);
    private final WorkScheduleVersion existing = new WorkScheduleVersion(UUID.randomUUID(), WORKER, SHIFT, DAY, false);
    private final WorkScheduleRepository repository = mock(WorkScheduleRepository.class);
    private final WorkerService workers = mock(WorkerService.class);
    private final WorkScheduleService service = new WorkScheduleService(repository, workers,
            Clock.fixed(DAY.atStartOfDay(ZONE).toInstant(), ZONE));

    @Test
    void assignsUnderLockWithoutChangingAnotherVersion() {
        LocalDate tomorrow = DAY.plusDays(1);
        WorkScheduleVersion assigned = service.assign(WORKER, SHIFT, tomorrow);
        var order = inOrder(workers, repository);
        order.verify(workers).lock(WORKER);
        order.verify(repository).findStartingOn(WORKER, tomorrow);
        order.verify(repository).insert(assigned);
        assertEquals(tomorrow, assigned.effectiveFrom());
        assertEquals(WORKER, assigned.workerId());
        verify(repository, never()).supersede(any());
    }

    @Test
    void retriesTheSameAssignmentWithoutAddingAVersion() {
        when(repository.findStartingOn(WORKER, DAY)).thenReturn(Optional.of(existing));
        assertEquals(existing, service.assign(WORKER, SHIFT, DAY));
        verify(repository, never()).insert(any());
        verify(repository, never()).supersede(any());
    }

    @Test
    void replacesOnlyTheVersionAtTheSameEffectiveDate() {
        when(repository.findStartingOn(WORKER, DAY)).thenReturn(Optional.of(existing));
        var updated = new WorkSchedule(LocalTime.of(9, 0), LocalTime.of(18, 0), 10);
        var replacement = service.assign(WORKER, updated, DAY);

        var order = inOrder(workers, repository);
        order.verify(workers).lock(WORKER);
        order.verify(repository).supersede(existing.id());
        order.verify(repository).insert(replacement);
        assertEquals(updated, replacement.schedule());
    }

    @Test
    void doesNotCreateRetroactiveAssignments() {
        assertThrows(ScheduleConflictException.class, () -> service.assign(WORKER, SHIFT, DAY.minusDays(1)));
        verify(repository, never()).insert(any());
    }

    @Test
    void scopesCurrentAndHistoryToTheLaborer() {
        when(repository.findApplicable(WORKER, DAY)).thenReturn(Optional.of(existing));
        when(repository.history(WORKER)).thenReturn(List.of(existing));

        assertEquals(existing, service.current(WORKER));
        assertEquals(List.of(existing), service.history(WORKER));
    }

    @Test
    void distinguishesAbsentScheduleFromAnExistingWorker() {
        assertThrows(WorkScheduleNotFoundException.class, () -> service.current(WORKER));
        verify(workers).find(WORKER);
    }
}
