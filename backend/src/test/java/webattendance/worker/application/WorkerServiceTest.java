package webattendance.worker.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import webattendance.worker.domain.Worker;
import webattendance.worker.domain.WorkerType;

class WorkerServiceTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);
    private static final ZoneId ZONE = ZoneId.of("America/Lima");
    private final WorkerRepository repository = mock(WorkerRepository.class);
    private final WorkerService service = new WorkerService(repository, Clock.fixed(DAY.atStartOfDay(ZONE).toInstant(), ZONE));

    @Test
    void generatesAnIdAndRecordsInitialActivityAfterInsertingTheWorker() {
        var worker = service.register(" Ana ", " Ejemplo ", WorkerType.ADMINISTRATIVE, "00012345", null);
        var order = inOrder(repository);
        order.verify(repository).create(worker);
        order.verify(repository).recordActivity(worker.id(), DAY, true);
        assertNotNull(worker.id());
        assertEquals("Ana", worker.firstNames());
        assertEquals("00012345", worker.dni());
    }

    @Test
    void updatesUnderLockAndPreservesIdAndLegacyNameWhenDeactivated() {
        var id = UUID.randomUUID();
        var existing = new Worker(id, null, null, WorkerType.TEACHER, null, true, "Ana del Río");
        when(repository.lock(id)).thenReturn(Optional.of(existing));

        var worker = service.update(id, "Ana", "del Río", WorkerType.ADMINISTRATIVE, null, false);

        assertEquals(id, worker.id());
        assertEquals(existing.legacyName(), worker.legacyName());
        assertFalse(worker.active());
        var order = inOrder(repository);
        order.verify(repository).lock(id);
        order.verify(repository).update(worker);
        order.verify(repository).recordActivity(id, DAY, false);
    }

    @Test
    void findsAndListsWorkersAndReportsAnUnknownId() {
        var worker = new Worker(UUID.randomUUID(), "Ana", "Ejemplo", WorkerType.TEACHER, null, true, null);
        when(repository.find(worker.id())).thenReturn(Optional.of(worker));
        when(repository.list()).thenReturn(List.of(worker));

        assertEquals(worker, service.find(worker.id()));
        assertEquals(List.of(worker), service.list());
        assertThrows(WorkerNotFoundException.class, () -> service.find(UUID.randomUUID()));
    }
}
