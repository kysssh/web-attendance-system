package webattendance.attendance.application;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import webattendance.attendance.domain.Attendance;
import webattendance.attendance.domain.AttendanceCorrection;
import webattendance.attendance.domain.AttendanceCorrectionRepository;
import webattendance.attendance.domain.AttendanceRecord;
import webattendance.attendance.domain.AttendanceRepository;
import webattendance.attendance.domain.MarkField;
import webattendance.calculation.domain.LunchPolicy;
import webattendance.schedule.application.WorkScheduleService;
import webattendance.worker.application.WorkerService;

@Service
@Transactional
@PreAuthorize("hasRole('ADMINISTRATOR')")
public class AttendanceService {

    private final AttendanceRepository repository;
    private final AttendanceCorrectionRepository corrections;
    private final WorkerService workers;
    private final WorkScheduleService schedules;
    private final Clock clock;
    private final LunchPolicy lunch;
    private final AttendanceQueryService queries;

    public AttendanceService(AttendanceRepository repository, AttendanceCorrectionRepository corrections,
                             WorkerService workers, WorkScheduleService schedules, Clock clock, LunchPolicy lunch,
                             AttendanceQueryService queries) {
        this.repository = repository;
        this.corrections = corrections;
        this.workers = workers;
        this.schedules = schedules;
        this.clock = clock;
        this.lunch = lunch;
        this.queries = queries;
    }

    public AttendanceQueryService.View checkIn(UUID workerId, LocalTime at) {
        var worker = workers.lock(workerId);
        if (!worker.active()) {
            throw new AttendanceConflictException("El laborador está inactivo.");
        }
        LocalDate day = LocalDate.now(clock);
        LocalDateTime entered = resolveTime(day, at);
        if (repository.hasOpen(workerId) || repository.hasEntryOn(workerId, day)) {
            throw new AttendanceConflictException("Ya existe una asistencia abierta o una entrada del laborador en esa fecha.");
        }
        var version = schedules.applicable(workerId, day).orElseThrow(() ->
                new AttendanceConflictException("Asigna un horario individual vigente antes de registrar la entrada."));
        UUID id = UUID.randomUUID();
        requireNonOverlapping(workerId, id, entered, day.plusDays(1).atStartOfDay());
        var attendance = new Attendance(id, worker.type(), version.schedule(), version.id(),
                new AttendanceRecord(workerId, entered), null, false, false);
        return queries.view(repository.save(attendance));
    }

    public AttendanceQueryService.View checkOut(UUID id, LocalTime at, boolean authorized, boolean overtimeRequested) {
        Attendance attendance = lockAttendance(id);
        if (!attendance.marks().isOpen()) {
            throw new AttendanceConflictException("La asistencia ya está cerrada.");
        }
        var entry = attendance.marks().entryAt();
        LocalDateTime exit = resolveTime(entry.toLocalDate(), at);
        requireValidInterval(entry, exit);
        UUID workerId = attendance.marks().workerId();
        requireNonOverlapping(workerId, id, entry, exit);
        var marks = attendance.marks().withExit(exit);
        var closed = new Attendance(id, attendance.workerType(), attendance.schedule(), attendance.scheduleId(),
                marks, deduction(id, marks), authorized, overtimeRequested);
        return queries.view(repository.save(closed));
    }

    public AttendanceQueryService.View correct(UUID id, MarkField field, LocalTime at, String reason,
                                               UUID actorId, String actor) {
        Attendance attendance = lockAttendance(id);
        var marks = attendance.marks();
        LocalDate day = marks.entryAt().toLocalDate();
        LocalDateTime changedAt = resolveTime(day, at);
        LocalDateTime previous = field == MarkField.ENTRY ? marks.entryAt() : marks.exitAt().orElseThrow(() ->
                new AttendanceConflictException("Registra primero la salida de la asistencia."));
        if (previous.equals(changedAt)) {
            throw new AttendanceConflictException("La corrección debe cambiar la hora registrada.");
        }

        LocalDateTime entry = field == MarkField.ENTRY ? changedAt : marks.entryAt();
        LocalDateTime exit = field == MarkField.EXIT ? changedAt : marks.exitAt().orElse(null);
        UUID workerId = marks.workerId();
        LocalDateTime bound = exit == null ? day.plusDays(1).atStartOfDay() : exit;
        requireNonOverlapping(workerId, id, entry, bound);
        var adjusted = new AttendanceRecord(workerId, entry);
        if (exit != null) {
            requireValidInterval(entry, exit);
            adjusted = adjusted.withExit(exit);
        }
        var correction = new AttendanceCorrection(UUID.randomUUID(), id, field, previous, changedAt, reason,
                clock.instant().truncatedTo(ChronoUnit.MICROS), actor, Objects.requireNonNull(actorId));
        Attendance updated = repository.save(attendance.withMarks(adjusted, deduction(id, adjusted)));
        corrections.insert(correction);
        return queries.view(updated);
    }

    private Attendance lockAttendance(UUID id) {
        UUID workerId = repository.findWorkerId(id).orElseThrow(AttendanceNotFoundException::new);
        workers.lock(workerId);
        return repository.find(id).orElseThrow(AttendanceNotFoundException::new);
    }

    private LocalDateTime resolveTime(LocalDate day, LocalTime requested) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (requested == null && !now.toLocalDate().equals(day)) {
            throw new AttendanceConflictException("Indica la hora de la marca para la fecha original de asistencia.");
        }
        LocalDateTime mark = requested == null ? now.truncatedTo(ChronoUnit.MINUTES) : day.atTime(requested);
        if (mark.isAfter(now)) {
            throw new IllegalArgumentException("La hora de marcación no puede estar en el futuro.");
        }
        return mark;
    }

    private void requireValidInterval(LocalDateTime entry, LocalDateTime exit) {
        if (exit.isBefore(entry) || !exit.toLocalDate().equals(entry.toLocalDate())) {
            throw new AttendanceConflictException("La salida debe ser igual o posterior a la entrada del mismo día.");
        }
    }

    private void requireNonOverlapping(UUID workerId, UUID id, LocalDateTime entry, LocalDateTime end) {
        if (repository.overlaps(workerId, id, entry, end)) {
            throw new AttendanceConflictException("La marcación se superpone con otra asistencia.");
        }
    }

    private Duration deduction(UUID id, AttendanceRecord marks) {
        if (marks.isOpen()) {
            return null;
        }
        Duration presence = Duration.between(marks.entryAt(), marks.exitAt().orElseThrow());
        Duration alreadyDeducted = repository.lunchDeductedForWorker(marks.workerId(), marks.entryAt().toLocalDate(), id);
        return lunch.deduct(presence, alreadyDeducted);
    }
}
