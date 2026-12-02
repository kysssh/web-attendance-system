package webattendance.worker.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import webattendance.worker.domain.Worker;
import webattendance.worker.domain.WorkerType;

class WorkerServiceTest {
    private final WorkerRepository repository = mock(WorkerRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final WorkerService service = new WorkerService(repository, encoder);

    @Test
    void registersWorkerAndSavesOnlyEncodedCredential() {
        var registration = service.register("  Ana Ejemplo  ", WorkerType.ADMINISTRATIVE);
        var encoded = ArgumentCaptor.forClass(String.class);
        verify(repository).create(eq(registration.worker()), encoded.capture());

        assertEquals("Ana Ejemplo", registration.worker().name());
        assertEquals(WorkerType.ADMINISTRATIVE, registration.worker().type());
        assertNotEquals(registration.initialPassword(), encoded.getValue());
        assertTrue(encoder.matches(registration.initialPassword(), encoded.getValue()));
        assertFalse(registration.toString().contains(registration.initialPassword()));
    }

    @Test
    void findsAndListsWorkersWithoutCredentials() {
        var worker = new Worker(UUID.randomUUID(), "Ana Ejemplo", WorkerType.TEACHER);
        when(repository.find(worker.id())).thenReturn(Optional.of(worker));
        when(repository.list()).thenReturn(List.of(worker));

        assertEquals(worker, service.find(worker.id()));
        assertEquals(List.of(worker), service.list());
    }

    @Test
    void rejectsAnUnknownWorker() {
        var id = UUID.randomUUID();
        when(repository.find(id)).thenReturn(Optional.empty());
        assertThrows(WorkerNotFoundException.class, () -> service.find(id));
    }
}
