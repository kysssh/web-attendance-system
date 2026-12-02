package webattendance.schedule.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.schedule.domain.WorkScheduleVersion;

class JpaWorkScheduleAdapterTest {
    private final WorkScheduleVersion version = new WorkScheduleVersion(UUID.randomUUID(), UUID.randomUUID(),
            new WorkSchedule(LocalTime.of(8, 0), LocalTime.of(17, 0), 5), LocalDate.of(2026, 12, 1), false);
    private final WorkScheduleJpaRepository rows = mock(WorkScheduleJpaRepository.class);
    private final JpaWorkScheduleAdapter adapter = new JpaWorkScheduleAdapter(rows);

    @Test
    void mapsApplicableScheduleWithWorkerAndTolerance() {
        when(rows.findFirstByWorkerIdAndSupersededFalseAndEffectiveFromLessThanEqualOrderByEffectiveFromDesc(
                version.workerId(), version.effectiveFrom())).thenReturn(Optional.of(new WorkScheduleRow(version)));
        assertEquals(Optional.of(version), adapter.findApplicable(version.workerId(), version.effectiveFrom()));
    }

    @Test
    void preservesAbsentScheduleForUnusedWorker() {
        assertEquals(Optional.empty(), adapter.findApplicable(UUID.randomUUID(), version.effectiveFrom()));
    }

    @Test
    void mapsTheScheduleBatchWithoutLosingVersionIdentity() {
        var ids = List.of(version.workerId());
        when(rows.findApplicable(ids, version.effectiveFrom())).thenReturn(List.of(new WorkScheduleRow(version)));
        assertEquals(List.of(version), adapter.findApplicable(ids, version.effectiveFrom()));
    }

    @Test
    void mapsHistoryIndependentlyOfCurrentApplicability() {
        var old = new WorkScheduleVersion(version.id(), version.workerId(), version.schedule(), version.effectiveFrom(), true);
        when(rows.findByWorkerIdOrderByEffectiveFromDescSupersededAscIdAsc(version.workerId()))
                .thenReturn(List.of(new WorkScheduleRow(old)));
        assertEquals(List.of(old), adapter.history(version.workerId()));
    }

    @Test
    void writesAReplacementWithoutDiscardingTheSupersededVersion() {
        var captured = ArgumentCaptor.forClass(WorkScheduleRow.class);
        var existing = new WorkScheduleRow(version);
        when(rows.findById(version.id())).thenReturn(Optional.of(existing));
        when(rows.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        adapter.insert(version);
        adapter.supersede(version.id());
        verify(rows).saveAndFlush(captured.capture());
        verify(rows).flush();
        assertEquals(true, existing.toDomain().superseded());
        assertEquals(version, captured.getValue().toDomain());
    }
}
