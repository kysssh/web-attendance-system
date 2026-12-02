package webattendance.attendance.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import webattendance.attendance.domain.Attendance;
import webattendance.attendance.domain.AttendanceCorrectionRepository;
import webattendance.attendance.domain.AttendanceRecord;
import webattendance.attendance.domain.AttendanceRepository;
import webattendance.attendance.domain.MarkField;
import webattendance.calculation.domain.AttendanceCalculator;
import webattendance.calculation.domain.EarlyDepartureCalculator;
import webattendance.calculation.domain.LateArrivalCalculator;
import webattendance.calculation.domain.LunchPolicy;
import webattendance.calculation.domain.OvertimeCalculator;
import webattendance.schedule.application.WorkScheduleService;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.schedule.domain.WorkScheduleVersion;
import webattendance.worker.application.WorkerService;
import webattendance.worker.domain.Worker;
import webattendance.worker.domain.WorkerType;

class AttendanceServiceTest {
    private static final UUID WORKER_ID = UUID.randomUUID();
    private static final UUID ATTENDANCE_ID = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.of(2026, 4, 15);
    private static final ZoneId ZONE = ZoneId.of("America/Lima");
    private static final WorkSchedule SHIFT = new WorkSchedule(LocalTime.of(8, 0), LocalTime.of(17, 0), 5);
    private static final WorkScheduleVersion VERSION = new WorkScheduleVersion(UUID.randomUUID(), WORKER_ID, SHIFT, DAY, false);
    private static final Worker WORKER = new Worker(WORKER_ID, "Ana", "Prueba", WorkerType.ADMINISTRATIVE, null, true, null);
    private final AttendanceRepository repository = mock(AttendanceRepository.class);
    private final AttendanceCorrectionRepository corrections = mock(AttendanceCorrectionRepository.class);
    private final WorkScheduleService schedules = mock(WorkScheduleService.class);
    private final WorkerService workers = mock(WorkerService.class);

    @BeforeEach
    void fixtures() {
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(workers.lock(WORKER_ID)).thenReturn(WORKER);
    }

    @Test
    void locksTheWorkerAndCopiesTheScheduleCategoryAndServerTime() {
        when(schedules.applicable(WORKER_ID, DAY)).thenReturn(Optional.of(VERSION));
        var result = serviceAt(DAY.atTime(8, 15, 59)).checkIn(WORKER_ID, null);

        assertEquals(SHIFT, result.attendance().schedule());
        assertEquals(VERSION.id(), result.attendance().scheduleId());
        assertEquals(WorkerType.ADMINISTRATIVE, result.attendance().workerType());
        assertEquals(DAY.atTime(8, 15), result.attendance().marks().entryAt());
        assertNull(result.calculations());
        var ordered = inOrder(workers, schedules, repository);
        ordered.verify(workers).lock(WORKER_ID);
        ordered.verify(schedules).applicable(WORKER_ID, DAY);
        ordered.verify(repository).save(any());
    }

    @Test
    void rejectsADuplicateOpenAttendance() {
        when(repository.hasOpen(WORKER_ID)).thenReturn(true);
        assertThrows(AttendanceConflictException.class, () -> serviceAt(DAY.atTime(9, 0)).checkIn(WORKER_ID, null));
        verify(repository, never()).save(any());
    }

    @Test
    void rejectsEntryWithoutAnIndividualScheduleOrWithAFutureMark() {
        var service = serviceAt(DAY.atTime(8, 0));
        assertThrows(AttendanceConflictException.class, () -> service.checkIn(WORKER_ID, null));
        assertThrows(IllegalArgumentException.class, () -> service.checkIn(WORKER_ID, LocalTime.of(8, 1)));
        verify(repository, never()).save(any());
    }

    @Test
    void closesWithTheHistoricalScheduleAndRemainingDailyLunch() {
        lookup(open());
        when(repository.lunchDeductedForWorker(WORKER_ID, DAY, ATTENDANCE_ID)).thenReturn(Duration.ofMinutes(15));

        var result = serviceAt(DAY.atTime(16, 0)).checkOut(ATTENDANCE_ID, null, true, false);

        assertEquals(SHIFT, result.attendance().schedule());
        assertEquals(Duration.ofMinutes(30), result.calculations().lunchDeduction());
        assertEquals(Duration.ZERO, result.calculations().lost());
        assertEquals(Duration.ofHours(1), result.calculations().unworkedAuthorized());
        verify(schedules, never()).applicable(WORKER_ID, DAY);
    }

    @Test
    void refusesToCloseAnAlreadyClosedAttendance() {
        lookup(open().withMarks(open().marks().withExit(DAY.atTime(16, 0)), Duration.ofMinutes(45)));

        assertThrows(AttendanceConflictException.class,
                () -> serviceAt(DAY.atTime(16, 5)).checkOut(ATTENDANCE_ID, null, false, false));
        verify(repository, never()).save(any());
    }

    @Test
    void rejectsCheckoutBeforeEntryAndAnUnknownAttendance() {
        lookup(open());
        var service = serviceAt(DAY.atTime(7, 59));

        assertThrows(AttendanceConflictException.class, () -> service.checkOut(ATTENDANCE_ID, null, false, false));
        assertThrows(AttendanceNotFoundException.class, () -> service.checkOut(UUID.randomUUID(), null, false, false));
        verify(repository, never()).save(any());
    }

    @Test
    void refusesToCorrectWithNoReasonOrReplaceAnExitThatWasNeverRecorded() {
        lookup(open());
        var service = serviceAt(DAY.atTime(18, 0));

        assertThrows(IllegalArgumentException.class,
                () -> service.correct(ATTENDANCE_ID, MarkField.ENTRY, LocalTime.of(7, 58), " ", UUID.randomUUID(), "admin"));
        assertThrows(AttendanceConflictException.class,
                () -> service.correct(ATTENDANCE_ID, MarkField.EXIT, LocalTime.of(17, 0), "Registro manual", UUID.randomUUID(), "admin"));
        verify(repository, never()).save(any());
        verify(corrections, never()).insert(any());
    }

    private void lookup(Attendance attendance) {
        when(repository.findWorkerId(ATTENDANCE_ID)).thenReturn(Optional.of(WORKER_ID));
        when(repository.find(ATTENDANCE_ID)).thenReturn(Optional.of(attendance));
    }

    private Attendance open() {
        return new Attendance(ATTENDANCE_ID, WORKER.type(), SHIFT, VERSION.id(),
                new AttendanceRecord(WORKER_ID, DAY.atTime(8, 0)), null, false, false);
    }

    private AttendanceService serviceAt(LocalDateTime time) {
        Clock clock = Clock.fixed(time.atZone(ZONE).toInstant(), ZONE);
        var calculator = new AttendanceCalculator(new EarlyDepartureCalculator(), new LateArrivalCalculator(),
                new OvertimeCalculator());
        var queries = new AttendanceQueryService(repository, corrections, workers, mock(AttendanceRoster.class),
                calculator, mock(webattendance.justification.domain.JustificationRepository.class), clock);
        return new AttendanceService(repository, corrections, workers, schedules, clock, new LunchPolicy(), queries);
    }
}
