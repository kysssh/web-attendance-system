package webattendance.attendance.application;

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
import webattendance.attendance.domain.AttendanceRecord;
import webattendance.attendance.domain.AttendanceRepository;
import webattendance.calculation.domain.AttendanceCalculator;
import webattendance.calculation.domain.EarlyDepartureCalculator;
import webattendance.calculation.domain.LunchPolicy;
import webattendance.calculation.domain.OvertimeCalculator;
import webattendance.schedule.application.WorkScheduleService;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.worker.application.WorkerService;
import webattendance.worker.domain.Worker;
import webattendance.worker.domain.WorkerType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AttendanceServiceTest {

    private static final UUID WORKER_ID = UUID.randomUUID();
    private static final UUID ATTENDANCE_ID = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.of(2026, 4, 15);
    private static final ZoneId ZONE = ZoneId.of("America/Lima");
    private static final WorkSchedule SHIFT = new WorkSchedule(LocalTime.of(8, 0), LocalTime.of(17, 0));
    private static final Worker WORKER = new Worker(WORKER_ID, "Ana", WorkerType.ADMINISTRATIVE);
    private final AttendanceRepository repository = mock(AttendanceRepository.class);
    private final WorkScheduleService schedules = mock(WorkScheduleService.class);
    private final WorkerService workers = mock(WorkerService.class);
    private final LunchPolicy lunch = new LunchPolicy();

    @BeforeEach
    void saveReturnsTheSubmittedSnapshot() {
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void checkInCopiesScheduleAndWorkerCategoryAndUsesServerTime() {
        LocalDateTime entered = DAY.atTime(8, 15);
        when(workers.find(WORKER_ID)).thenReturn(WORKER);
        when(schedules.findCurrent()).thenReturn(Optional.of(SHIFT));

        var result = serviceAt(entered).checkIn(WORKER_ID);

        assertEquals(SHIFT, result.attendance().schedule());
        assertEquals(WorkerType.ADMINISTRATIVE, result.attendance().workerType());
        assertEquals(entered, result.attendance().marks().entryAt());
        assertNull(result.calculations());
        var order = inOrder(repository);
        order.verify(repository).lockWorker(WORKER_ID);
        order.verify(repository).latestForWorker(WORKER_ID);
        order.verify(repository).save(any());
    }

    @Test
    void rejectsTheSecondCheckInForAnOpenAttendance() {
        when(workers.find(WORKER_ID)).thenReturn(WORKER);
        when(repository.latestForWorker(WORKER_ID)).thenReturn(Optional.of(open()));

        assertThrows(AttendanceConflictException.class, () -> serviceAt(DAY.atTime(9, 0)).checkIn(WORKER_ID));
        verify(repository, never()).save(any());
    }

    @Test
    void rejectsCheckInWithoutAConfiguredSchedule() {
        when(workers.find(WORKER_ID)).thenReturn(WORKER);

        assertThrows(AttendanceConflictException.class, () -> serviceAt(DAY.atTime(8, 0)).checkIn(WORKER_ID));
        verify(repository, never()).save(any());
    }

    @Test
    void checkOutUsesHistoricalScheduleAndRemainingDailyDeduction() {
        when(repository.findWorkerId(ATTENDANCE_ID)).thenReturn(Optional.of(WORKER_ID));
        when(repository.find(ATTENDANCE_ID)).thenReturn(Optional.of(open()));
        when(repository.lunchDeductedForWorker(WORKER_ID, DAY)).thenReturn(Duration.ofMinutes(15));

        var result = serviceAt(DAY.atTime(16, 0)).checkOut(ATTENDANCE_ID);

        assertEquals(SHIFT, result.attendance().schedule());
        assertEquals(Duration.ofMinutes(30), result.calculations().lunchDeduction());
        assertEquals(Duration.ofHours(1), result.calculations().earlyDeparture());
        verify(schedules, never()).findCurrent();
        var order = inOrder(repository);
        order.verify(repository).findWorkerId(ATTENDANCE_ID);
        order.verify(repository).lockWorker(WORKER_ID);
        order.verify(repository).find(ATTENDANCE_ID);
        order.verify(repository).lunchDeductedForWorker(WORKER_ID, DAY);
        order.verify(repository).save(any());
    }

    @Test
    void rejectsCheckOutOfAnAlreadyClosedAttendance() {
        var closed = new Attendance(ATTENDANCE_ID, WORKER.type(), SHIFT,
                open().marks().withExit(DAY.atTime(16, 0)), Duration.ofMinutes(45));
        when(repository.findWorkerId(ATTENDANCE_ID)).thenReturn(Optional.of(WORKER_ID));
        when(repository.find(ATTENDANCE_ID)).thenReturn(Optional.of(closed));

        assertThrows(AttendanceConflictException.class, () -> serviceAt(DAY.atTime(16, 5)).checkOut(ATTENDANCE_ID));
        verify(repository, never()).save(any());
    }

    @Test
    void rejectsCheckOutBeforeEntryAndAnUnknownAttendance() {
        when(repository.findWorkerId(ATTENDANCE_ID)).thenReturn(Optional.of(WORKER_ID));
        when(repository.find(ATTENDANCE_ID)).thenReturn(Optional.of(open()));
        var service = serviceAt(DAY.atTime(7, 59));

        assertThrows(AttendanceConflictException.class, () -> service.checkOut(ATTENDANCE_ID));
        assertThrows(AttendanceNotFoundException.class, () -> service.checkOut(UUID.randomUUID()));
        verify(repository, never()).save(any());
    }

    private Attendance open() {
        return new Attendance(ATTENDANCE_ID, WORKER.type(), SHIFT,
                new AttendanceRecord(WORKER_ID, DAY.atTime(8, 0)), null);
    }

    private AttendanceService serviceAt(LocalDateTime time) {
        Clock clock = Clock.fixed(time.atZone(ZONE).toInstant(), ZONE);
        var calculator = new AttendanceCalculator(new EarlyDepartureCalculator(),
                new OvertimeCalculator(OvertimeCalculator.Recognition.PENDING), lunch);
        return new AttendanceService(repository, workers, schedules, clock, lunch, calculator);
    }
}
