package webattendance.attendance.application;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import webattendance.attendance.domain.Attendance;
import webattendance.attendance.domain.AttendanceRecord;
import webattendance.attendance.domain.AttendanceRepository;
import webattendance.calculation.domain.AttendanceCalculator;
import webattendance.calculation.domain.LunchPolicy;
import webattendance.schedule.application.WorkScheduleService;
import webattendance.schedule.domain.WorkSchedule;
import webattendance.worker.application.WorkerService;
import webattendance.worker.domain.Worker;

@Service
@Transactional(readOnly = true)
public class AttendanceService {

    public record View(Attendance attendance, AttendanceCalculator.Totals calculations) {}

    private final AttendanceRepository repository;
    private final WorkerService workers;
    private final WorkScheduleService schedules;
    private final Clock clock;
    private final LunchPolicy lunch;
    private final AttendanceCalculator calculator;

    public AttendanceService(AttendanceRepository repository, WorkerService workers, WorkScheduleService schedules,
                             Clock clock, LunchPolicy lunch, AttendanceCalculator calculator) {
        this.repository = repository;
        this.workers = workers;
        this.schedules = schedules;
        this.clock = clock;
        this.lunch = lunch;
        this.calculator = calculator;
    }

    @Transactional
    public View checkIn(UUID workerId) {
        Worker worker = workers.find(workerId);
        repository.lockWorker(worker.id());
        LocalDateTime entered = now();
        repository.latestForWorker(worker.id()).ifPresent(previous -> {
            if (previous.marks().isOpen()) {
                throw new AttendanceConflictException("El trabajador ya tiene una asistencia abierta.");
            }
            if (!entered.isAfter(previous.marks().entryAt()) || entered.isBefore(previous.marks().exitAt().orElseThrow())) {
                throw new AttendanceConflictException("La entrada se superpone con una asistencia registrada.");
            }
        });
        WorkSchedule schedule = schedules.findCurrent().orElseThrow(() ->
                new AttendanceConflictException("Configura el horario formal antes de registrar una entrada."));
        Attendance attendance = new Attendance(UUID.randomUUID(), worker.type(), schedule,
                new AttendanceRecord(worker.id(), entered), null);
        return view(repository.save(attendance));
    }

    @Transactional
    public View checkOut(UUID attendanceId) {
        UUID workerId = repository.findWorkerId(attendanceId).orElseThrow(AttendanceNotFoundException::new);
        repository.lockWorker(workerId);
        Attendance attendance = get(attendanceId);
        if (!attendance.marks().isOpen()) {
            throw new AttendanceConflictException("La asistencia ya está cerrada.");
        }
        LocalDateTime exited = now();
        if (exited.isBefore(attendance.marks().entryAt())) {
            throw new AttendanceConflictException("La salida no puede ser anterior a la entrada.");
        }
        AttendanceRecord closed = attendance.marks().withExit(exited);
        Duration presence = Duration.between(closed.entryAt(), exited);
        Duration alreadyDeducted = repository.lunchDeductedForWorker(workerId, closed.entryAt().toLocalDate());
        Duration deduction = lunch.deduct(presence, alreadyDeducted);
        return view(repository.save(new Attendance(attendance.id(), attendance.workerType(), attendance.schedule(),
                closed, deduction)));
    }

    public View find(UUID attendanceId) {
        return view(get(attendanceId));
    }

    public List<View> list() {
        return repository.list().stream().map(this::view).toList();
    }

    private Attendance get(UUID attendanceId) {
        return repository.find(attendanceId).orElseThrow(AttendanceNotFoundException::new);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }

    private View view(Attendance attendance) {
        if (attendance.marks().isOpen()) {
            return new View(attendance, null);
        }
        return new View(attendance, calculator.calculate(attendance.workerType(), attendance.schedule(),
                attendance.marks(), attendance.lunchDeduction()));
    }
}
