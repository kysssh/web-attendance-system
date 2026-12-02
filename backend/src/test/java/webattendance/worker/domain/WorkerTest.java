package webattendance.worker.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WorkerTest {
    private static final UUID ID = new UUID(0L, 1L);

    @Test
    void storesBothNamesAndPreservesLeadingZeroesInDni() {
        var worker = new Worker(ID, " Ana ", " Ríos ", WorkerType.ADMINISTRATIVE, "00123456", true, null);

        assertEquals(ID, worker.id());
        assertEquals("Ana", worker.firstNames());
        assertEquals("Ríos", worker.lastNames());
        assertEquals(WorkerType.ADMINISTRATIVE, worker.type());
        assertEquals("00123456", worker.dni());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "\t"})
    void rejectsNamesWithoutText(String name) {
        assertThrows(IllegalArgumentException.class, () ->
                new Worker(ID, name, "Ríos", WorkerType.TEACHER, null, true, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1234567", "123456789", "0000000X", "       1"})
    void rejectsInvalidDni(String dni) {
        assertThrows(IllegalArgumentException.class, () ->
                new Worker(ID, "Ana", "Ríos", WorkerType.TEACHER, dni, true, null));
    }

    @Test
    void requiresIdAndCategory() {
        assertThrows(NullPointerException.class, () ->
                new Worker(null, "Ana", "Ríos", WorkerType.LABORER, null, true, null));
        assertThrows(NullPointerException.class, () ->
                new Worker(ID, "Ana", "Ríos", null, null, true, null));
        assertThrows(IllegalArgumentException.class, () ->
                new Worker(ID, "Ana", null, WorkerType.LABORER, null, true, null));
    }

    @Test
    void readsAnAmbiguousNameWithoutInventingTheSplit() {
        var worker = new Worker(ID, null, null, WorkerType.LABORER, null, true, "Ana María de la Rosa");
        assertNull(worker.firstNames());
        assertNull(worker.lastNames());
        assertEquals("Ana María de la Rosa", worker.legacyName());
    }
}
