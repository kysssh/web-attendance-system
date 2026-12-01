package webattendance.worker.domain;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WorkerTest {

    private static final UUID WORKER_ID = new UUID(0L, 1L);

    @Test
    void representsTheWorkerAndTheirLaborCategory() {
        Worker worker = new Worker(WORKER_ID, "Ana Ejemplo", WorkerType.ADMINISTRATIVE);

        assertEquals(WORKER_ID, worker.id());
        assertEquals("Ana Ejemplo", worker.name());
        assertEquals(WorkerType.ADMINISTRATIVE, worker.type());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "\t"})
    void rejectsNamesWithoutText(String name) {
        assertThrows(IllegalArgumentException.class, () -> new Worker(WORKER_ID, name, WorkerType.TEACHER));
    }

    @Test
    void requiresIdentifierNameAndCategory() {
        assertThrows(NullPointerException.class, () -> new Worker(null, "Ana Ejemplo", WorkerType.LABORER));
        assertThrows(NullPointerException.class, () -> new Worker(WORKER_ID, null, WorkerType.LABORER));
        assertThrows(NullPointerException.class, () -> new Worker(WORKER_ID, "Ana Ejemplo", null));
    }
}
